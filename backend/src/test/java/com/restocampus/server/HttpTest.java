package com.restocampus.server;

import com.google.gson.*;
import com.restocampus.config.Settings;
import com.restocampus.support.TestDatabase;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import com.restocampus.support.TestFiles;

import java.net.URI;
import java.net.http.*;
import java.nio.file.Path;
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
        try (var db = new TestDatabase();
             var server = new CampusServer(new Settings("127.0.0.1",0,"http://localhost:8081",
                     ZoneId.systemDefault(),data,db.db),db.tx,"admin@u.edu",password);
             var client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build()) {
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
            json("GET","/menus",ada,null,200);
            assertEquals(1,json("GET","/produits?q=jus&categorieId=3",ada,null,200).getAsJsonArray().size());
            json("POST","/utilisateurs",admin,Map.of("nom","Chef","email","chef@u.edu","role","CHEF","password",password),201);
            long cookId = json("POST","/utilisateurs",admin,Map.of("nom","Lou","email","lou@u.edu",
                    "role","CUISINIER","distribution",true,"password",password),201).getAsJsonObject().get("id").getAsLong();
            String chef = login("chef");
            String cook = login("lou");
            request("POST","/import/produits",admin,"nom,prix,categorieId\nPomme,4,1\nPoire,-1,1","text/csv",400);
            assertEquals(0,json("GET","/produits?q=pomme",admin,null,200).getAsJsonArray().size());
            request("POST","/import/produits",admin,"nom,prix,categorieId\nPomme,4,1","text/csv",201);
            json("POST","/commandes",ada,Map.of("menuId",1,"lignes",List.of()),400);
            long id = json("POST","/commandes",ada,Map.of("menuId",1,"lignes",
                    List.of(Map.of("produitId",1,"quantite",1))),201).getAsJsonObject().get("id").getAsLong();
            String path = "/commandes/"+id;
            json("POST","/paiements",ada,Map.of("commandeId",id,"mode","TPE"),201);
            json("GET","/tickets/"+id,admin,null,403);
            var ticket = json("GET","/tickets/"+id,ada,null,200).getAsJsonObject();
            json("POST",path+"/affectation",chef,Map.of("cuisinierId",cookId,"priorite",5),200);
            json("GET","/produits/1/recette",cook,null,200);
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
            json("POST","/auth/logout",ada,null,200);
            json("GET","/profil",ada,null,401);
        }
    }
}
