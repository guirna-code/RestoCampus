package com.restocampus.service;

import com.restocampus.dto.Inputs.*;
import com.restocampus.enums.Role;
import com.restocampus.exception.*;
import com.restocampus.security.Actor;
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
            var supplier = catalog.saveRef(manager,com.restocampus.model.Fournisseur.class,null,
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
            catalog.delete(chef,com.restocampus.model.Menu.class,menu.id());
            assertTrue(catalog.menus(chef,tomorrow).isEmpty());
        }
    }
}
