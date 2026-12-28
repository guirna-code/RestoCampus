package com.restocampus.services;

import com.restocampus.dto.Inputs.*;
import com.restocampus.enums.Role;
import com.restocampus.exceptions.*;
import com.restocampus.dto.Actor;
import com.restocampus.models.Fournisseur;
import com.restocampus.models.Menu;
import com.restocampus.models.Produit;
import com.restocampus.support.TestDatabase;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import java.math.BigDecimal;
import java.time.*;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named="RESTO_TEST_DB_URL",matches=".+")
class CatalogTest {
    @Test void maintainMenuAndStock() throws Exception {
        try (var db = new TestDatabase()) {
            Clock clock = Clock.systemDefaultZone();
            var catalog = new CatalogService(db.tx, clock);
            var inventory = new InventoryService(db.tx, clock);
            var manager = new Actor(1,Role.MANAGER,false);
            var chef = new Actor(2,Role.CHEF,false);
            var supplier = catalog.saveRef(manager,Fournisseur.class,null,
                    new ReferenceData("Fruits","supplier@u.edu"));
            var ingredient = inventory.create(manager,new IngredientData("Pomme","kg",BigDecimal.ONE,BigDecimal.TEN));
            var item = catalog.saveProduct(manager,null,new ProductData("Compote", BigDecimal.TEN,1,true));
            for (int i=1; i<=2; i++) {
                var recipe = new RecipeData("Cuire",List.of(new Component(ingredient.ingredientId(),BigDecimal.valueOf(i))));
                catalog.recipe(chef,item.id(),recipe);
                assertEquals(i,catalog.recipe(chef,item.id()).ingredients().getFirst().quantite().intValueExact());
            }
            var tomorrow = LocalDate.now(clock).plusDays(1);
            var menu = catalog.saveMenu(chef,null,new MenuData(tomorrow.toString(),1,List.of(item.id())));
            assertEquals(1,catalog.menus(manager,tomorrow).size());
            var refill = new Movement(ingredient.ingredientId(),BigDecimal.TEN,supplier.id());
            assertThrows(AccesRefuseException.class, () -> inventory.move(chef,refill));
            assertFalse(inventory.move(manager,refill).bas());
            assertThrows(StockInsuffisantException.class, () -> inventory.move(manager,
                    new Movement(ingredient.ingredientId(), BigDecimal.valueOf(-12), null)));
            assertEquals(11,inventory.list(chef,false).stream().filter(i -> i.ingredientId()==ingredient.ingredientId())
                    .findFirst().orElseThrow().quantite().intValueExact());
            catalog.delete(chef,Menu.class,menu.id());
            assertTrue(catalog.menus(chef,tomorrow).isEmpty());
        }
    }

    @Test void editsArePersistedAndHiddenProductsStayInHistory() throws Exception {
        try (var db = new TestDatabase()) {
            Clock clock = Clock.systemDefaultZone();
            var catalog = new CatalogService(db.tx, clock);
            var inventory = new InventoryService(db.tx, clock);
            var search = new SearchService(db.tx);
            var manager = new Actor(1, Role.MANAGER, false);
            var chef = new Actor(2, Role.CHEF, false);
            var client = new Actor(3, Role.CLIENT, false);
            assertThrows(AccesRefuseException.class, () -> catalog.refs(chef, Fournisseur.class));

            var stock = inventory.create(manager, new IngredientData("Kiwi", "kg", BigDecimal.ONE, BigDecimal.ZERO));
            inventory.edit(manager, stock.ingredientId(), new IngredientData("Kiwi vert", null, null, BigDecimal.TEN));
            assertTrue(inventory.list(chef, true).stream().anyMatch(item ->
                    item.nom().equals("Kiwi vert") && item.quantite().intValueExact() == 1));

            var product = catalog.saveProduct(manager, null, new ProductData("Glace", BigDecimal.TEN, 1, true));
            var renamed = new ProductData("Glace au kiwi", BigDecimal.ONE, 1, true);
            assertThrows(AccesRefuseException.class, () -> catalog.saveProduct(chef, product.id(), renamed));
            catalog.saveProduct(manager, product.id(), renamed);
            assertEquals(product.id(), search.products(client, "KIWI", 1L, false).getFirst().id());

            LocalDate day = LocalDate.now(clock).plusDays(2);
            var menu = catalog.saveMenu(chef, null, new MenuData(day.toString(), 1, List.of(product.id())));
            var updated = new MenuData(day.plusDays(1).toString(), 1, List.of(product.id(), product.id()));
            catalog.saveMenu(chef, menu.id(), updated);
            assertTrue(catalog.menus(client, day).isEmpty());
            assertEquals(1, catalog.menus(client, day.plusDays(1)).getFirst().produits().size());

            catalog.delete(manager, Produit.class, product.id());
            assertTrue(search.products(client, "kiwi", null, false).isEmpty());
            assertTrue(catalog.menus(client, day.plusDays(1)).getFirst().produits().isEmpty());
            assertFalse(catalog.menus(chef, day.plusDays(1)).getFirst().produits().getFirst().disponible());
        }
    }
}
