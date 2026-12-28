package com.restocampus.console;

import com.restocampus.controllers.CatalogController;
import com.restocampus.dto.Inputs.*;
import com.restocampus.dto.Views.*;
import com.restocampus.enums.Role;
import com.restocampus.models.*;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

final class ProduitConsole {
    private final ConsoleUtils input;
    private final AuthConsole auth;
    private final CatalogController controller;

    ProduitConsole(ConsoleUtils input, AuthConsole auth, CatalogController controller) {
        this.input = input;
        this.auth = auth;
        this.controller = controller;
    }

    void manage() {
        int choice;
        if (auth.role() == Role.MANAGER) {
            choice = input.menu("Produits et recettes", "Retour", "Lister", "Rechercher",
                    "Consulter une recette", "Définir une recette", "Créer un produit",
                    "Modifier un produit", "Retirer un produit");
        } else {
            choice = input.menu("Produits et recettes", "Retour", "Lister", "Rechercher",
                    "Consulter une recette", "Définir une recette");
        }
        switch (choice) {
            case 1 -> list();
            case 2 -> search();
            case 3 -> recipe();
            case 4 -> editRecipe();
            case 5 -> save(null);
            case 6 -> save(input.id("N° produit"));
            case 7 -> delete(Produit.class, "Retirer ce produit ?");
        }
    }

    boolean list() {
        List<Product> products = controller.products(auth.actor(), "", null, false);
        display(products);
        return !products.isEmpty();
    }

    void search() {
        String name = input.text("Nom du produit (facultatif)");
        showReferences(Categorie.class);
        Long category = input.optionalId("N° catégorie");
        boolean descending = input.confirm("Trier par prix décroissant ?");
        display(controller.products(auth.actor(), name, category, descending));
    }

    void display(List<Product> products) {
        if (products.isEmpty()) {
            System.out.println("Aucun produit.");
            return;
        }
        System.out.println("N°      Produit                    Catégorie          Prix (MAD)     Disponible");
        for (Product product : products) {
            System.out.printf("%-7d %-26s %-18s %-14s %s%n", product.id(), product.nom(),
                    product.categorie(), product.prix(), product.disponible() ? "oui" : "non");
        }
    }

    private void save(Long id) {
        if (!showReferences(Categorie.class)) return;
        long category = input.id("N° catégorie");
        String name = input.text("Nom du produit");
        BigDecimal price = input.decimal("Prix (MAD)");
        boolean available = input.confirm("Disponible ?");
        ProductData data = new ProductData(name, price, category, available);
        Product product = controller.saveProduct(auth.actor(), id, data);
        System.out.println("Produit #" + product.id() + " enregistré.");
    }

    void recipe() {
        long product = input.id("N° produit");
        Recipe recipe = controller.recipe(auth.actor(), product);
        for (Part part : recipe.ingredients()) {
            System.out.printf("#%d  %s  %s %s%n", part.ingredientId(), part.nom(), part.quantite(), part.unite());
        }
        System.out.println(recipe.instructions());
    }

    private void editRecipe() {
        long product = input.id("N° produit");
        List<Supply> ingredients = controller.list(auth.actor(), false);
        StockConsole.display(ingredients);
        if (ingredients.isEmpty()) return;
        List<Component> parts = new ArrayList<>();
        do {
            long ingredient = input.id("N° ingrédient");
            BigDecimal quantity = input.decimal("Quantité pour une portion");
            parts.add(new Component(ingredient, quantity));
        } while (parts.size() < 100 && input.confirm("Ajouter un autre ingrédient ?"));
        String instructions = input.text("Instructions");
        if (input.confirm("Enregistrer cette recette et remplacer l'ancienne ?")) {
            controller.recipe(auth.actor(), product, new RecipeData(instructions, parts));
            System.out.println("Recette enregistrée.");
        }
    }

    void references() {
        switch (input.menu("Catalogue", "Retour", "Restaurants", "Catégories", "Fournisseurs")) {
            case 1 -> manageReferences(Restaurant.class, "Restaurants", "Adresse");
            case 2 -> manageReferences(Categorie.class, "Catégories", null);
            case 3 -> manageReferences(Fournisseur.class, "Fournisseurs", "Contact");
        }
    }

    boolean showReferences(Class<? extends Reference> type) {
        List<Ref> values = controller.refs(auth.actor(), type);
        if (values.isEmpty()) System.out.println("Liste vide.");
        for (Ref value : values) {
            System.out.printf("#%d  %s  %s%n", value.id(), value.nom(), value.detail());
        }
        return !values.isEmpty();
    }

    private void manageReferences(Class<? extends Reference> type, String title, String detailLabel) {
        showReferences(type);
        int choice = input.menu(title, "Retour", "Ajouter", "Modifier", "Supprimer");
        switch (choice) {
            case 1, 2 -> {
                Long id = choice == 1 ? null : input.id("N° à modifier");
                String name = input.text("Nom");
                String detail = detailLabel == null ? "" : input.text(detailLabel);
                Ref value = controller.saveRef(auth.actor(), type, id, new ReferenceData(name, detail));
                System.out.printf("#%d  %s enregistré.%n", value.id(), value.nom());
            }
            case 3 -> delete(type, "Supprimer cet élément ?");
        }
    }

    private void delete(Class<?> type, String prompt) {
        long id = input.id("N° de l'élément");
        if (input.confirm(prompt)) {
            controller.delete(auth.actor(), type, id);
            System.out.println("Catalogue mis à jour.");
        }
    }
}
