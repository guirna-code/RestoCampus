package com.restocampus.console;

import com.restocampus.controllers.AuthController;
import com.restocampus.dto.Actor;
import com.restocampus.dto.Views.*;
import com.restocampus.enums.Role;
import com.restocampus.dto.Inputs.*;
import java.util.List;

final class AuthConsole {
    private final ConsoleUtils input;
    private final AuthController controller;
    private Login session;

    AuthConsole(ConsoleUtils input, AuthController controller) {
        this.input = input;
        this.controller = controller;
    }

    boolean connected() {
        return session != null;
    }

    Role role() {
        return session.user().role();
    }

    Actor actor() {
        // Vérifier le jeton et les droits actuels avant chaque opération.
        return controller.authenticate(session.token());
    }

    void register() {
        String name = input.text("Nom");
        String email = input.text("E-mail");
        System.out.println("Choisissez un mot de passe de 12 à 128 caractères.");
        controller.register(new Signup(name, email, input.password()));
        System.out.println("Compte client créé. Vous pouvez vous connecter.");
    }

    void login() {
        String email = input.text("E-mail");
        session = controller.login(new Credentials(email, input.password()), "console");
        System.out.println("Bienvenue " + session.user().nom() + " !");
    }

    void logout() {
        if (connected()) {
            controller.logout(session.token());
            session = null;
        }
    }

    void profile() {
        User profile = controller.profile(actor());
        display(profile);
        if (input.confirm("Modifier le profil ?")) {
            String name = input.optionalText("Nom");
            String email = input.optionalText("E-mail");
            display(controller.update(actor(), profile.id(), new Edit(name, email, null, null)));
        }
    }

    void notifications() {
        List<Notice> notices = controller.notifications(actor());
        if (notices.isEmpty()) System.out.println("Aucune notification.");
        for (Notice notice : notices) {
            System.out.printf("%s  %s%n", notice.date(), notice.message());
        }
    }

    void cooks() {
        List<Ref> cooks = controller.cooks(actor());
        if (cooks.isEmpty()) System.out.println("Aucun cuisinier actif.");
        for (Ref cook : cooks) {
            System.out.printf("#%d  %s%n", cook.id(), cook.nom());
        }
    }

    void users() {
        switch (input.menu("Utilisateurs", "Retour", "Lister", "Créer un compte", "Modifier un compte")) {
            case 1 -> controller.users(actor()).forEach(this::display);
            case 2 -> create();
            case 3 -> update();
        }
    }

    private void create() {
        int choice = input.menu("Rôle", "Retour", "Client", "Manager", "Chef", "Cuisinier");
        Role role;
        switch (choice) {
            case 1 -> role = Role.CLIENT;
            case 2 -> role = Role.MANAGER;
            case 3 -> role = Role.CHEF;
            case 4 -> role = Role.CUISINIER;
            default -> { return; }
        }
        boolean distribution = role == Role.CUISINIER && input.confirm("Autoriser la distribution ?");
        String name = input.text("Nom");
        String email = input.text("E-mail");
        System.out.println("Choisissez un mot de passe de 12 à 128 caractères.");
        NewUser user = new NewUser(name, email, input.password(), role, distribution);
        display(controller.create(actor(), user));
    }

    private void update() {
        long id = input.id("N° utilisateur");
        User user = controller.users(actor()).stream().filter(u -> u.id() == id).findFirst().orElseThrow();
        display(user);
        String name = input.optionalText("Nom");
        String email = input.optionalText("E-mail");
        Boolean active = null;
        Boolean distribution = null;
        if (input.confirm(user.actif() ? "Désactiver le compte ?" : "Réactiver le compte ?")) {
            active = !user.actif();
        }
        if (user.role() == Role.CUISINIER) {
            String question = user.distribution() ? "Retirer le droit de distribution ?" : "Autoriser la distribution ?";
            if (input.confirm(question)) distribution = !user.distribution();
        }
        display(controller.update(actor(), id, new Edit(name, email, active, distribution)));
    }

    private void display(User user) {
        System.out.printf("#%d  %s  %s  %s  %s%s%n", user.id(), user.nom(), user.email(), user.role(),
                user.actif() ? "actif" : "inactif", user.distribution() ? "  distribution autorisée" : "");
    }
}
