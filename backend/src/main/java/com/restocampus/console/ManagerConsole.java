package com.restocampus.console;

import com.restocampus.exceptions.FileImportException;

final class ManagerConsole {
    static void menu(MainConsole app) throws FileImportException {
        int choice = app.input.menu("Manager", "Déconnexion",
                "Utilisateurs", "Restaurants, catégories et fournisseurs", "Produits et recettes",
                "Menus", "Stocks", "Commandes", "Détail d'une commande", "Annuler une commande",
                "Paiements", "Rapports et fichiers", "Notifications", "Mon profil");
        switch (choice) {
            case 1 -> app.auth.users();
            case 2 -> app.produits.references();
            case 3 -> app.produits.manage();
            case 4 -> app.menus.manage();
            case 5 -> app.stocks.manage();
            case 6 -> app.commandes.list();
            case 7 -> app.commandes.details();
            case 8 -> app.commandes.cancel();
            case 9 -> app.paiements.list();
            case 10 -> app.rapports.menu();
            case 11 -> app.auth.notifications();
            case 12 -> app.auth.profile();
            case 0 -> app.auth.logout();
        }
    }
}
