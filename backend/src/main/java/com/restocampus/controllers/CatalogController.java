package com.restocampus.controllers;

import com.restocampus.dto.Actor;
import com.restocampus.dto.Inputs.*;
import com.restocampus.dto.Views.*;
import com.restocampus.models.*;
import com.restocampus.services.*;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import static com.restocampus.enums.Role.*;

public final class CatalogController {
    private final CatalogService catalog;
    private final SearchService search;
    private final InventoryService stock;
    private final Clock clock;

    public CatalogController(CatalogService catalog, SearchService search, InventoryService stock, Clock clock) {
        this.catalog = catalog;
        this.search = search;
        this.stock = stock;
        this.clock = clock;
    }

    public List<Ref> refs(Actor actor, Class<? extends Reference> type) {
        return catalog.refs(actor, type);
    }

    public Ref saveRef(Actor actor, Class<? extends Reference> type, Long id, ReferenceData data) {
        return catalog.saveRef(actor, type, id, data);
    }

    public void delete(Actor actor, Class<?> type, long id) {
        catalog.delete(actor, type, id);
    }

    public Product saveProduct(Actor actor, Long id, ProductData data) {
        return catalog.saveProduct(actor, id, data);
    }

    public Recipe recipe(Actor actor, long productId) {
        return catalog.recipe(actor, productId);
    }

    public Recipe recipe(Actor actor, long productId, RecipeData data) {
        return catalog.recipe(actor, productId, data);
    }

    public List<DailyMenu> menus(Actor actor, LocalDate day) {
        return catalog.menus(actor, day);
    }

    public DailyMenu saveMenu(Actor actor, Long id, MenuData data) {
        return catalog.saveMenu(actor, id, data);
    }

    public List<Product> products(Actor actor, String query, Long categoryId, boolean descending) {
        return search.products(actor, query, categoryId, descending);
    }

    public Supply create(Actor actor, IngredientData data) {
        return stock.create(actor, data);
    }

    public Supply edit(Actor actor, long id, IngredientData data) {
        return stock.edit(actor, id, data);
    }

    public Supply move(Actor actor, Movement movement) {
        return stock.move(actor, movement);
    }

    public List<Supply> list(Actor actor, boolean low) {
        return stock.list(actor, low);
    }

    public int shortage(Actor actor, long ingredientId) {
        return stock.shortage(actor, ingredientId);
    }

    void routes(Router r) {
        references(r, "/categories", Categorie.class);
        references(r, "/restaurants", Restaurant.class);
        references(r, "/fournisseurs", Fournisseur.class, MANAGER);

        r.on("GET", "/produits", 200, q -> products(q.actor(), q.param("q", ""),
                q.optionalId("categorieId"), "desc".equals(q.param("tri", "asc"))));
        r.on("POST", "/produits", 201, q -> saveProduct(q.actor(), null, q.body(ProductData.class)), MANAGER);
        r.on("PUT", "/produits/{id}", 200, q -> saveProduct(q.actor(), q.id(), q.body(ProductData.class)), MANAGER);
        r.on("DELETE", "/produits/{id}", 200, q -> {
            delete(q.actor(), Produit.class, q.id());
            return true;
        }, MANAGER);
        r.on("GET", "/produits/{id}/recette", 200, q -> recipe(q.actor(), q.id()), CHEF, MANAGER, CUISINIER);
        r.on("PUT", "/produits/{id}/recette", 200, q -> recipe(q.actor(), q.id(), q.body(RecipeData.class)), CHEF, MANAGER);

        r.on("GET", "/menus", 200, q -> menus(q.actor(), q.day(clock)));
        r.on("POST", "/menus", 201, q -> saveMenu(q.actor(), null, q.body(MenuData.class)), MANAGER, CHEF);
        r.on("PUT", "/menus/{id}", 200, q -> saveMenu(q.actor(), q.id(), q.body(MenuData.class)), MANAGER, CHEF);
        r.on("DELETE", "/menus/{id}", 200, q -> {
            delete(q.actor(), Menu.class, q.id());
            return true;
        }, MANAGER, CHEF);
        r.on("GET", "/stocks", 200, q -> list(q.actor(), Boolean.parseBoolean(q.param("bas", "false"))), MANAGER, CHEF, CUISINIER);
        r.on("POST", "/ingredients", 201, q -> create(q.actor(), q.body(IngredientData.class)), MANAGER);
        r.on("PUT", "/ingredients/{id}", 200, q -> edit(q.actor(), q.id(), q.body(IngredientData.class)), MANAGER);
        r.on("POST", "/stocks/mouvements", 201, q -> move(q.actor(), q.body(Movement.class)), MANAGER);
        r.on("POST", "/stocks/{id}/rupture", 200, q -> Map.of("notifies",shortage(q.actor(), q.id())), CHEF, CUISINIER);
    }

    private void references(Router r, String path, Class<? extends Reference> type,
                            com.restocampus.enums.Role... readers) {
        r.on("GET", path, 200, q -> refs(q.actor(), type), readers);
        r.on("POST", path, 201, q -> saveRef(q.actor(), type, null, q.body(ReferenceData.class)), MANAGER);
        r.on("PUT", path+"/{id}", 200, q -> saveRef(q.actor(), type, q.id(), q.body(ReferenceData.class)), MANAGER);
        r.on("DELETE", path+"/{id}", 200, q -> {
            delete(q.actor(), type, q.id());
            return true;
        }, MANAGER);
    }
}
