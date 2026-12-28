package com.restocampus.console;

import com.restocampus.controllers.CatalogController;
import com.restocampus.dto.Inputs.IngredientData;
import com.restocampus.dto.Inputs.Movement;
import com.restocampus.dto.Views.Supply;
import java.math.BigDecimal;
import java.util.List;

final class StockConsole {
    private final ConsoleUtils input;
    private final AuthConsole auth;
    private final CatalogController controller;

    StockConsole(ConsoleUtils input, AuthConsole auth, CatalogController controller) {
        this.input = input;
        this.auth = auth;
        this.controller = controller;
    }

    void manage() {
        switch (input.menu("Stocks", "Retour", "Tous les stocks", "Stocks bas",
                "Créer un ingrédient", "Modifier le nom et le seuil", "Enregistrer un mouvement")) {
            case 1 -> display(controller.list(auth.actor(), false));
            case 2 -> display(controller.list(auth.actor(), true));
            case 3 -> create();
            case 4 -> update();
            case 5 -> move();
        }
    }

    void kitchen() {
        switch (input.menu("Stocks", "Retour", "Tous les stocks", "Stocks bas", "Signaler une rupture")) {
            case 1 -> display(controller.list(auth.actor(), false));
            case 2 -> display(controller.list(auth.actor(), true));
            case 3 -> {
                long id = input.id("N° ingrédient");
                int count = controller.shortage(auth.actor(), id);
                System.out.println("Nombre de managers prévenus : " + count);
            }
        }
    }

    static void display(List<Supply> stocks) {
        if (stocks.isEmpty()) {
            System.out.println("Aucun ingrédient dans cette liste.");
            return;
        }
        System.out.println("N°      Ingrédient                 Unité      Quantité     Seuil        Alerte");
        for (Supply stock : stocks) {
            System.out.printf("%-7d %-26s %-10s %-12s %-12s %s%n", stock.ingredientId(), stock.nom(),
                    stock.unite(), stock.quantite(), stock.seuil(), stock.bas() ? "STOCK BAS" : "");
        }
    }

    private void create() {
        String name = input.text("Nom de l'ingrédient");
        String unit = input.text("Unité (g, ml, pièce...)");
        BigDecimal quantity = input.decimal("Stock initial");
        BigDecimal threshold = input.decimal("Seuil d'alerte");
        IngredientData data = new IngredientData(name, unit, quantity, threshold);
        display(List.of(controller.create(auth.actor(), data)));
    }

    private void update() {
        long id = input.id("N° ingrédient");
        String name = input.text("Nom de l'ingrédient");
        BigDecimal threshold = input.decimal("Seuil d'alerte");
        IngredientData data = new IngredientData(name, null, null, threshold);
        display(List.of(controller.edit(auth.actor(), id, data)));
    }

    private void move() {
        long id = input.id("N° ingrédient");
        BigDecimal delta = input.decimal("Quantité signée (+ pour une entrée, - pour une sortie)");
        Long supplier = input.optionalId("N° fournisseur");
        Movement movement = new Movement(id, delta, supplier);
        display(List.of(controller.move(auth.actor(), movement)));
    }
}
