package com.restocampus.console;

import com.restocampus.enums.StatutCommande;

final class CuisinierConsole {
    static void menu(MainConsole app) {
        int choice = app.input.menu("Cuisinier", "Déconnexion",
                "Mes commandes", "Détail d'une commande", "Commencer la préparation",
                "Marquer comme prête", "Menus du campus", "Consulter une recette", "Stocks",
                "Notifications", "Mon profil", "Distribuer avec un ticket (si autorisé)");
        switch (choice) {
            case 1 -> app.commandes.list();
            case 2 -> app.commandes.details();
            case 3 -> app.commandes.changeStatus(StatutCommande.EN_PREPARATION);
            case 4 -> app.commandes.changeStatus(StatutCommande.PRETE);
            case 5 -> app.menus.browse();
            case 6 -> app.produits.recipe();
            case 7 -> app.stocks.kitchen();
            case 8 -> app.auth.notifications();
            case 9 -> app.auth.profile();
            case 10 -> app.tickets.validate();
            case 0 -> app.auth.logout();
        }
    }
}
