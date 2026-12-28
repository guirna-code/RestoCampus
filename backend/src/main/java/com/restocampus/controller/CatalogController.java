package com.restocampus.controller;

import com.restocampus.dto.Inputs.*;
import com.restocampus.model.*;
import com.restocampus.server.Router;
import com.restocampus.service.*;
import java.time.Clock;
import java.util.Map;
import static com.restocampus.enums.Role.*;

public final class CatalogController {
    public CatalogController(Router r, CatalogService catalog, SearchService search, InventoryService stock, Clock clock) {
        references(r, catalog, "/categories", Categorie.class);
        references(r, catalog, "/restaurants", Restaurant.class);
        references(r, catalog, "/fournisseurs", Fournisseur.class, MANAGER);

        r.on("GET", "/produits", 200, q -> search.products(q.actor(), q.param("q",""),
                q.optionalId("categorieId"), "desc".equals(q.param("tri","asc"))));
        r.on("POST", "/produits", 201, q -> catalog.saveProduct(q.actor(), null, q.body(ProductData.class)), MANAGER);
        r.on("PUT", "/produits/{id}", 200, q -> catalog.saveProduct(q.actor(), q.id(), q.body(ProductData.class)), MANAGER);
        r.on("DELETE", "/produits/{id}", 200, q -> {
            catalog.delete(q.actor(), Produit.class, q.id());
            return true;
        }, MANAGER);
        r.on("GET", "/produits/{id}/recette", 200, q -> catalog.recipe(q.actor(), q.id()), CHEF, MANAGER, CUISINIER);
        r.on("PUT", "/produits/{id}/recette", 200, q -> catalog.recipe(q.actor(), q.id(), q.body(RecipeData.class)), CHEF, MANAGER);

        r.on("GET", "/menus", 200, q -> catalog.menus(q.actor(), q.day(clock)));
        r.on("POST", "/menus", 201, q -> catalog.saveMenu(q.actor(), null, q.body(MenuData.class)), MANAGER, CHEF);
        r.on("PUT", "/menus/{id}", 200, q -> catalog.saveMenu(q.actor(), q.id(), q.body(MenuData.class)), MANAGER, CHEF);
        r.on("DELETE", "/menus/{id}", 200, q -> {
            catalog.delete(q.actor(), Menu.class, q.id());
            return true;
        }, MANAGER, CHEF);
        r.on("GET", "/stocks", 200, q -> stock.list(q.actor(), Boolean.parseBoolean(q.param("bas","false"))), MANAGER, CHEF, CUISINIER);
        r.on("POST", "/ingredients", 201, q -> stock.create(q.actor(), q.body(IngredientData.class)), MANAGER);
        r.on("PUT", "/ingredients/{id}", 200, q -> stock.edit(q.actor(), q.id(), q.body(IngredientData.class)), MANAGER);
        r.on("POST", "/stocks/mouvements", 201, q -> stock.move(q.actor(), q.body(Movement.class)), MANAGER);
        r.on("POST", "/stocks/{id}/rupture", 200, q -> Map.of("notifies",stock.shortage(q.actor(),q.id())), CHEF, CUISINIER);
    }

    private void references(Router r, CatalogService catalog, String path, Class<? extends Reference> type,
                            com.restocampus.enums.Role... readers) {
        r.on("GET", path, 200, q -> catalog.refs(type), readers);
        r.on("POST", path, 201, q -> catalog.saveRef(q.actor(),type,null,q.body(ReferenceData.class)), MANAGER);
        r.on("PUT", path+"/{id}", 200, q -> catalog.saveRef(q.actor(),type,q.id(),q.body(ReferenceData.class)), MANAGER);
        r.on("DELETE", path+"/{id}", 200, q -> {
            catalog.delete(q.actor(), type, q.id());
            return true;
        }, MANAGER);
    }
}
