package com.restocampus.console;

import com.restocampus.controllers.AuthController;
import com.restocampus.controllers.CatalogController;
import com.restocampus.controllers.OrderController;
import com.restocampus.controllers.ReportController;
import com.restocampus.exceptions.*;
import java.io.UncheckedIOException;
import java.time.Clock;
import java.util.NoSuchElementException;
import java.util.concurrent.CompletionException;

public final class MainConsole {
    final ConsoleUtils input;
    final AuthConsole auth;
    final ProduitConsole produits;
    final MenuConsole menus;
    final StockConsole stocks;
    final CommandeConsole commandes;
    final PaiementConsole paiements;
    final TicketConsole tickets;
    final RapportConsole rapports;

    public MainConsole(AuthController accounts, CatalogController catalog, OrderController orders,
                       ReportController reports, Clock clock) {
        this(accounts, catalog, orders, reports, new ConsoleUtils(clock));
    }

    MainConsole(AuthController accounts, CatalogController catalog, OrderController orders,
                ReportController reports, ConsoleUtils input) {
        this.input = input;
        auth = new AuthConsole(input, accounts);
        produits = new ProduitConsole(input, auth, catalog);
        menus = new MenuConsole(input, auth, catalog, produits);
        stocks = new StockConsole(input, auth, catalog);
        commandes = new CommandeConsole(input, auth, orders, menus);
        paiements = new PaiementConsole(input, auth, orders);
        tickets = new TicketConsole(input, auth, orders);
        rapports = new RapportConsole(input, auth, reports);
    }

    public static void serverStarted(String host, int port) {
        System.out.printf("API RestoCampus disponible sur http://%s:%d/api%n", host, port);
    }

    public static void startupError(Exception failure) {
        if (failure instanceof IllegalStateException && failure.getMessage() != null
                && failure.getMessage().startsWith("RESTO_")) {
            System.err.println("Variable d'environnement manquante : " + failure.getMessage());
        } else if (failure instanceof DatabaseException) {
            System.err.println("Connexion impossible. Vérifiez les paramètres PostgreSQL.");
        } else if (failure instanceof ValidationException) {
            System.err.println("Vérifiez l'adresse et le mot de passe du premier manager.");
        } else {
            System.err.println("Démarrage impossible. Vérifiez la configuration, le port et le dossier de données.");
        }
    }

    public void run() {
        try {
            while (!input.finished()) {
                try {
                    if (auth.connected()) {
                        roleMenu();
                    } else {
                        switch (input.menu("RestoCampus", "Quitter", "Connexion", "Inscription client")) {
                            case 1 -> auth.login();
                            case 2 -> auth.register();
                            case 0 -> { return; }
                        }
                    }
                } catch (AuthentificationException failure) {
                    System.out.println(auth.connected() ? "Session expirée." : "Identifiants incorrects ou compte inactif.");
                    auth.logout();
                } catch (NoSuchElementException failure) {
                    if (!input.finished()) System.out.println("Élément introuvable.");
                } catch (DatabaseException | CompletionException failure) {
                    System.out.println("Opération impossible. Vérifiez la connexion et les données saisies.");
                } catch (UncheckedIOException failure) {
                    System.out.println("Fichier inaccessible. Vérifiez le dossier de données.");
                } catch (AccesRefuseException | CommandeIntrouvableException | PaiementException |
                         ProduitIntrouvableException | RateLimitException | StockInsuffisantException |
                         TicketInvalideException | ValidationException | FileImportException failure) {
                    System.out.println(failure.getMessage());
                } catch (IllegalArgumentException | IllegalStateException failure) {
                    System.out.println("Vérifiez les données saisies et l'état de la commande.");
                }
            }
        } finally {
            // Révoquer aussi le jeton si le terminal est fermé en cours de saisie.
            auth.logout();
            System.out.println("Au revoir !");
        }
    }

    private void roleMenu() throws FileImportException {
        switch (auth.role()) {
            case CLIENT -> ClientConsole.menu(this);
            case MANAGER -> ManagerConsole.menu(this);
            case CHEF -> ChefConsole.menu(this);
            case CUISINIER -> CuisinierConsole.menu(this);
        }
    }
}
