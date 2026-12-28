package com.restocampus.console;

import com.restocampus.controllers.CatalogController;
import com.restocampus.dto.Inputs.MenuData;
import com.restocampus.dto.Views.DailyMenu;
import com.restocampus.models.Menu;
import com.restocampus.models.Restaurant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

final class MenuConsole {
    private final ConsoleUtils input;
    private final AuthConsole auth;
    private final CatalogController controller;
    private final ProduitConsole products;

    MenuConsole(ConsoleUtils input, AuthConsole auth, CatalogController controller, ProduitConsole products) {
        this.input = input;
        this.auth = auth;
        this.controller = controller;
        this.products = products;
    }

    void manage() {
        switch (input.menu("Menus", "Retour", "Consulter", "Créer", "Modifier", "Supprimer")) {
            case 1 -> browse();
            case 2 -> save(null);
            case 3 -> save(input.id("N° menu"));
            case 4 -> delete();
        }
    }

    void browse() {
        display(input.date());
    }

    boolean display(LocalDate day) {
        List<DailyMenu> menus = controller.menus(auth.actor(), day);
        if (menus.isEmpty()) System.out.println("Aucun menu pour le " + day + ".");
        for (DailyMenu menu : menus) {
            System.out.printf("%nMenu #%d  %s  %s%n", menu.id(), menu.restaurant(), menu.jour());
            products.display(menu.produits());
        }
        return menus.stream().anyMatch(menu -> !menu.produits().isEmpty());
    }

    private void save(Long id) {
        if (!products.showReferences(Restaurant.class)) return;
        long restaurant = input.id("N° restaurant");
        LocalDate day = input.date();
        if (!products.list()) return;
        List<Long> productIds = new ArrayList<>();
        do {
            productIds.add(input.id("N° produit"));
        } while (productIds.size() < 200 && input.confirm("Ajouter un autre produit ?"));
        MenuData data = new MenuData(day.toString(), restaurant, productIds);
        DailyMenu menu = controller.saveMenu(auth.actor(), id, data);
        System.out.println("Menu #" + menu.id() + " enregistré.");
    }

    private void delete() {
        long id = input.id("N° menu");
        if (input.confirm("Supprimer le menu #" + id + " ?")) {
            controller.delete(auth.actor(), Menu.class, id);
            System.out.println("Menu supprimé.");
        }
    }
}
