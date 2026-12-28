package com.restocampus.console;

final class ChefConsole {
    static void menu(MainConsole app) {
        int choice = app.input.menu("Chef", "Déconnexion",
                "Commandes en cuisine", "Détail d'une commande", "Affecter à un cuisinier",
                "Valider un plat prêt", "Distribuer avec un ticket", "Menus", "Produits et recettes",
                "Stocks", "Notifications", "Mon profil");
        switch (choice) {
            case 1 -> app.commandes.list();
            case 2 -> app.commandes.details();
            case 3 -> app.commandes.assign();
            case 4 -> app.commandes.approve();
            case 5 -> app.tickets.validate();
            case 6 -> app.menus.manage();
            case 7 -> app.produits.manage();
            case 8 -> app.stocks.kitchen();
            case 9 -> app.auth.notifications();
            case 10 -> app.auth.profile();
            case 0 -> app.auth.logout();
        }
    }
}
