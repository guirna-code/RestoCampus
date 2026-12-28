package com.restocampus.controllers;

import com.google.gson.*;
import com.restocampus.config.Settings;
import com.restocampus.config.Application;
import com.restocampus.support.TestDatabase;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import com.restocampus.support.TestFiles;

import java.net.URI;
import java.net.http.*;
import java.time.*;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named="RESTO_TEST_DB_URL",matches=".+")
class HttpTest extends TestFiles {
    private final Gson gson = new Gson();
    private HttpClient http;
    private String base;
    private final String password = UUID.randomUUID().toString();

    private HttpResponse<String> request(String method, String path, String token, String body,
                                         String type, int status) throws Exception {
        var req = HttpRequest.newBuilder(URI.create(base+path)).timeout(Duration.ofSeconds(30))
                .header("Content-Type",type).header("Origin","http://localhost:8081")
                .method(method, HttpRequest.BodyPublishers.ofString(body));
        if (token != null) req.header("Authorization","Bearer "+token);
        var response = http.send(req.build(),HttpResponse.BodyHandlers.ofString());
        assertEquals(status,response.statusCode(),method+" "+path+" "+response.body());
        assertEquals("http://localhost:8081",response.headers().firstValue("Access-Control-Allow-Origin").orElseThrow());
        assertFalse(response.body().contains("passwordHash"));
        assertFalse(response.body().contains(password));
        return response;
    }
    private JsonElement json(String method,String path,String token,Object body,int status) throws Exception {
        var raw = request(method,path,token,gson.toJson(body),"application/json",status);
        var data = JsonParser.parseString(raw.body()).getAsJsonObject();
        assertEquals(status<400,data.get("success").getAsBoolean());
        if (status>=400) assertEquals(status,data.getAsJsonObject("error").get("status").getAsInt());
        return data.get("data");
    }
    private String login(String user) throws Exception {
        return json("POST","/auth/login",null,Map.of("email",user+"@u.edu","password",password),200)
                .getAsJsonObject().get("token").getAsString();
    }

    @Test void fullCounterService() throws Exception {
        try (var db = new TestDatabase()) {
            var settings = new Settings("127.0.0.1", 0, "http://localhost:8081", ZoneId.systemDefault(), data, db.db);
            runScenario(settings);
        }
    }

    private void runScenario(Settings settings) throws Exception {
        try (var app = new Application(settings, "admin@u.edu", password);
             var server = new CampusServer(settings, app);
             var client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build()) {
            app.start();
            server.start();
            http = client;
            base = "http://127.0.0.1:"+server.port()+"/api";
            json("GET","/health",null,null,200);
            json("GET","/menus",null,null,401);
            json("GET","/auth/login",null,null,405);
            json("GET","/missing",null,null,404);
            request("POST","/auth/login",null,"{","application/json",400);
            var signed = json("POST","/auth/register",null,Map.of("nom","Ada","email","ada@u.edu",
                    "password",password,"role","MANAGER"),201);
            assertEquals("CLIENT",signed.getAsJsonObject().get("role").getAsString());
            String ada = login("ada");
            String admin = login("admin");
            json("GET","/utilisateurs",ada,null,403);
            JsonObject menu = json("GET", "/menus", ada, null, 200).getAsJsonArray().get(0).getAsJsonObject();
            long menuId = menu.get("id").getAsLong();
            long productId = json("GET", "/produits?q=couscous", ada, null, 200).getAsJsonArray()
                    .get(0).getAsJsonObject().get("id").getAsLong();
            assertEquals(1,json("GET","/produits?q=jus&categorieId=3",ada,null,200).getAsJsonArray().size());
            json("POST","/utilisateurs",admin,Map.of("nom","Chef","email","chef@u.edu","role","CHEF","password",password),201);
            long cookId = json("POST","/utilisateurs",admin,Map.of("nom","Lou","email","lou@u.edu",
                    "role","CUISINIER","distribution",true,"password",password),201).getAsJsonObject().get("id").getAsLong();
            json("PUT", "/profil", ada, Map.of("nom", "Ada Test"), 200);
            json("PUT", "/profil", ada, Map.of("distribution", true), 403);
            assertEquals("Ada Test", json("GET", "/profil", ada, null, 200).getAsJsonObject().get("nom").getAsString());
            assertEquals(4, json("GET", "/utilisateurs", admin, null, 200).getAsJsonArray().size());
            json("PUT", "/utilisateurs/" + cookId, admin, Map.of("nom", "Lou Test"), 200);
            String chef = login("chef");
            assertEquals(1, json("GET", "/cuisiniers", chef, null, 200).getAsJsonArray().size());
            String cook = login("lou");
            request("POST","/import/produits",admin,"nom,prix,categorieId\nPomme,4,1\nPoire,-1,1","text/csv",400);
            assertEquals(0,json("GET","/produits?q=pomme",admin,null,200).getAsJsonArray().size());
            request("POST","/import/produits",admin,"nom,prix,categorieId\nPomme,4,1","text/csv",201);
            json("POST","/commandes",ada,Map.of("menuId",menuId,"lignes",List.of()),400);
            long id = json("POST","/commandes",ada,Map.of("menuId",menuId,"lignes",
                    List.of(Map.of("produitId",productId,"quantite",1))),201).getAsJsonObject().get("id").getAsLong();
            String path = "/commandes/"+id;
            json("POST","/paiements",ada,Map.of("commandeId",id,"mode","TPE"),201);
            json("GET","/tickets/"+id,admin,null,403);
            var ticket = json("GET","/tickets/"+id,ada,null,200).getAsJsonObject();
            HttpRequest qr = HttpRequest.newBuilder(URI.create(base + "/tickets/" + id + "/qr"))
                    .header("Authorization", "Bearer " + ada).GET().build();
            var png = http.send(qr, HttpResponse.BodyHandlers.ofByteArray());
            assertEquals(200, png.statusCode());
            assertEquals("image/png", png.headers().firstValue("Content-Type").orElseThrow());
            assertNotNull(javax.imageio.ImageIO.read(new java.io.ByteArrayInputStream(png.body())));
            json("POST",path+"/affectation",chef,Map.of("cuisinierId",cookId,"priorite",5),200);
            json("GET","/produits/"+productId+"/recette",cook,null,200);
            json("PATCH",path+"/statut",cook,Map.of("statut","PRETE"),409);
            for (String state : List.of("EN_PREPARATION","PRETE"))
                json("PATCH",path+"/statut",cook,Map.of("statut",state),200);
            json("POST",path+"/validation",chef,null,200);
            var code = Map.of("code",ticket.get("code").getAsString());
            json("POST","/tickets/validation",cook,code,200);
            json("POST","/tickets/validation",cook,code,409);
            assertEquals("RETIREE",json("GET",path,ada,null,200).getAsJsonObject().get("statut").getAsString());
            assertTrue(json("GET","/notifications",ada,null,200).getAsJsonArray().size()>=5);
            assertTrue(request("GET",path+"/recu",ada,"","text/plain",200).body().contains("17.10"));
            assertEquals(1,json("GET","/statistiques",admin,null,200).getAsJsonObject().get("nombre").getAsInt());
            for (String report : List.of("commandes","statistiques","stocks","snapshot"))
                assertFalse(request("GET","/export/"+report,admin,"","text/plain",200).body().isBlank());
            assertEquals(1, json("GET", "/paiements", admin, null, 200).getAsJsonArray().size());
            assertEquals(1, json("GET", "/statistiques/recentes", admin, null, 200)
                    .getAsJsonObject().get("nombre").getAsInt());
            json("GET", "/statistiques", chef, null, 403);
            var order = Map.of("menuId", menuId, "lignes", List.of(Map.of("produitId", productId, "quantite", 1)));
            long unpaid = json("POST", "/commandes", ada, order, 201).getAsJsonObject().get("id").getAsLong();
            var page = json("GET", "/commandes?page=0&size=1", ada, null, 200).getAsJsonObject();
            assertEquals(unpaid, page.getAsJsonArray("items").get(0).getAsJsonObject().get("id").getAsLong());
            json("POST", "/commandes/" + unpaid + "/annulation", ada, null, 200);
            json("POST","/auth/logout",ada,null,200);
            json("GET","/profil",ada,null,401);
        }
    }

    @Test void catalogAndInventoryRoutes() throws Exception {
        try (var db = new TestDatabase()) {
            var settings = new Settings("127.0.0.1", 0, "http://localhost:8081", ZoneId.systemDefault(), data, db.db);
            try (var app = new Application(settings, "admin@u.edu", password);
                 var server = new CampusServer(settings, app);
                 var client = HttpClient.newHttpClient()) {
                server.start();
                http = client;
                base = "http://127.0.0.1:" + server.port() + "/api";
                String admin = login("admin");

                for (String endpoint : List.of("/restaurants", "/categories", "/fournisseurs")) {
                    var ref = Map.of("nom", "Temporaire", "detail", "Campus");
                    long id = json("POST", endpoint, admin, ref, 201).getAsJsonObject().get("id").getAsLong();
                    json("PUT", endpoint + "/" + id, admin, Map.of("nom", "Renommé", "detail", "Campus"), 200);
                    assertTrue(json("GET", endpoint, admin, null, 200).toString().contains("Renommé"));
                    json("DELETE", endpoint + "/" + id, admin, null, 200);
                    json("DELETE", endpoint + "/" + id, admin, null, 404);
                }

                request("POST", "/import/ingredients", admin, "nom,unite,quantite,seuil\nCitron,g,4,2",
                        "text/csv", 201);
                var ingredient = Map.of("nom", "Kiwi", "unite", "kg", "quantite", 3, "seuil", 1);
                long kiwi = json("POST", "/ingredients", admin, ingredient, 201)
                        .getAsJsonObject().get("ingredientId").getAsLong();
                json("PUT", "/ingredients/" + kiwi, admin, Map.of("nom", "Kiwi vert", "seuil", 2), 200);
                var movement = Map.of("ingredientId", kiwi, "delta", -2);
                json("POST", "/stocks/mouvements", admin, movement, 201);
                json("POST", "/stocks/mouvements", admin, movement, 409);
                assertTrue(json("GET", "/stocks?bas=true", admin, null, 200).toString().contains("Kiwi vert"));
                json("POST", "/utilisateurs", admin, Map.of("nom", "Chef", "email", "chef@u.edu",
                        "role", "CHEF", "password", password), 201);
                String chef = login("chef");
                json("GET", "/fournisseurs", chef, null, 403);
                json("POST", "/stocks/" + kiwi + "/rupture", chef, null, 200);
                assertTrue(json("GET", "/notifications", admin, null, 200).toString().contains("Kiwi vert"));

                var product = Map.of("nom", "Jus vert", "prix", 12, "categorieId", 3);
                long juice = json("POST", "/produits", admin, product, 201).getAsJsonObject().get("id").getAsLong();
                json("PUT", "/produits/" + juice, admin, product, 200);
                var recipe = Map.of("instructions", "Mixer", "ingredients", List.of(Map.of("ingredientId", kiwi, "quantite", 1)));
                json("PUT", "/produits/" + juice + "/recette", chef, recipe, 200);
                String day = LocalDate.now(settings.zone()).plusDays(1).toString();
                var menu = Map.of("restaurantId", 1, "jour", day, "produitIds", List.of(juice));
                long menuId = json("POST", "/menus", chef, menu, 201).getAsJsonObject().get("id").getAsLong();
                json("PUT", "/menus/" + menuId, chef, menu, 200);
                json("DELETE", "/menus/" + menuId, chef, null, 200);
                json("DELETE", "/produits/" + juice, admin, null, 200);
                assertEquals(0, json("GET", "/produits?q=vert", chef, null, 200).getAsJsonArray().size());
            }
        }
    }
}
