package com.restocampus.security;

import com.restocampus.exception.*;
import com.restocampus.service.AuthService;
import com.restocampus.service.AuthService.*;
import com.restocampus.support.TestDatabase;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import java.time.Clock;
import java.util.UUID;
import static com.restocampus.enums.Role.*;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named = "RESTO_TEST_DB_URL", matches = ".+")
class AuthServiceTest {
    @Test void registrationBootstrapAuthorizationAndRevocation() throws Exception {
        try (var db = new TestDatabase()) {
            var auth = new AuthService(db.tx, Clock.systemUTC());
            String password = UUID.randomUUID().toString();
            var signup = new Signup("Ali", " Ali@example.org ", password);
            var student = auth.register(signup);
            assertEquals(CLIENT, student.role());
            assertEquals("ali@example.org", student.email());
            assertThrows(ValidationException.class, () -> auth.register(signup));
            assertThrows(ValidationException.class, () -> auth.bootstrap(student.email(), password));
            auth.bootstrap("manager@example.org", password);
            auth.bootstrap("another@example.org", password);
            var login = auth.login(new Credentials("MANAGER@example.org", password), "localhost");
            var manager = auth.authenticate(login.token());
            assertEquals(MANAGER, manager.role());
            assertEquals(2, auth.users(manager).size());
            assertThrows(AccesRefuseException.class, () ->
                    auth.update(manager, manager.id(), new Edit(null, null, false, null)));
            assertThrows(AuthentificationException.class, () ->
                    auth.login(new Credentials(student.email(), password + "!"), "localhost"));
            var userLogin = auth.login(new Credentials(student.email(), password), "localhost");
            var client = auth.authenticate(userLogin.token());
            assertEquals(CLIENT, client.role());
            assertThrows(AccesRefuseException.class, () -> auth.users(client));
            assertThrows(AccesRefuseException.class, () ->
                    auth.update(client, student.id(), new Edit(null, null, null, true)));
            assertThrows(AccesRefuseException.class, () ->
                    auth.update(client, manager.id(), new Edit("Denied", null, null, null)));
            auth.update(client, student.id(), new Edit("Ali Kamal", null, null, null));
            assertEquals("Ali Kamal", auth.profile(client).nom());
            var create = new NewUser("Lina", "cook@example.org", password, CUISINIER, false);
            assertThrows(AccesRefuseException.class, () -> auth.create(client, create));
            var cook = auth.create(manager, create);
            var cookLogin = auth.login(new Credentials(cook.email(), password), "localhost");
            assertFalse(auth.authenticate(cookLogin.token()).distribution());
            auth.update(manager, cook.id(), new Edit(null, null, null, true));
            assertTrue(auth.authenticate(cookLogin.token()).distribution());
            auth.update(manager, cook.id(), new Edit(null, null, false, null));
            assertTrue(auth.cooks(manager).isEmpty());
            assertThrows(AuthentificationException.class, () ->
                    auth.login(new Credentials(cook.email(), password), "localhost"));
            auth.update(manager, cook.id(), new Edit(null, null, true, null));
            assertThrows(AuthentificationException.class, () -> auth.authenticate(cookLogin.token()));
            auth.logout(userLogin.token());
            assertThrows(AuthentificationException.class, () -> auth.authenticate(userLogin.token()));
        }
    }
}
