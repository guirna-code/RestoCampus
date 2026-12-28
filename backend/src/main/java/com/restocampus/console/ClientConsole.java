package com.restocampus.console;

final class ClientConsole {
    static void menu(MainConsole app) {
        int choice = app.input.menu("Client", "Déconnexion",
                "Menus du campus", "Rechercher un produit", "Passer une commande",
                "Mes commandes", "Détail d'une commande", "Annuler une commande",
                "Payer", "Voir un reçu", "Mon ticket", "Notifications", "Mon profil");
        switch (choice) {
            case 1 -> app.menus.browse();
            case 2 -> app.produits.search();
            case 3 -> app.commandes.place();
            case 4 -> app.commandes.list();
            case 5 -> app.commandes.details();
            case 6 -> app.commandes.cancel();
            case 7 -> app.paiements.pay();
            case 8 -> app.paiements.receipt();
            case 9 -> app.tickets.show();
            case 10 -> app.auth.notifications();
            case 11 -> app.auth.profile();
            case 0 -> app.auth.logout();
        }
    }
}
