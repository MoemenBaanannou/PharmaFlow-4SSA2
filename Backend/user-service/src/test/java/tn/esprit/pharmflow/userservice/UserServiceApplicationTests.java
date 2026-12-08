package tn.esprit.pharmflow.userservice;

import static org.assertj.core.api.Assertions.assertThat;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import tools.jackson.databind.ObjectMapper;

import tn.esprit.pharmflow.userservice.messaging.UtilisateurDesactiveRepository;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.datasource.url=jdbc:h2:mem:users;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa", "spring.jpa.hibernate.ddl-auto=create-drop",
        "eureka.client.enabled=false", "user.messaging.enabled=false",
        "spring.security.user.name=test-admin", "spring.security.user.password=test-only"
})
class UserServiceApplicationTests {

    @LocalServerPort
    private int port;

    @Autowired
    private ObjectMapper json;

    @Autowired
    private UtilisateurDesactiveRepository outbox;

    @Autowired
    private UtilisateurRepository users;

    private String adminCookie;
    private String adminCsrf;

    private final HttpClient client = HttpClient.newHttpClient();

    @Test
    void managesUsersAndRecordsDeactivationOnce() throws Exception {
        assertThat(call("GET", "/api/users", null, false).statusCode()).isEqualTo(401);

        String request = """
                {"nom":"Acteur de test","email":"ACTEUR@example.org","role":"PHARMACIEN"}
                """;
        var created = call("POST", "/api/users", request, true);
        assertThat(created.statusCode()).isEqualTo(201);
        var user = json.readTree(created.body());
        assertThat(user.get("email").asString()).isEqualTo("acteur@example.org");
        assertThat(user.get("statut").asString()).isEqualTo("INVITE");
        long id = user.get("id").asLong();
        String path = "/api/users/" + id;
        assertThat(created.headers().firstValue("Location")).contains(path);
        assertThat(call("POST", "/api/users", request, true).statusCode()).isEqualTo(409);
        assertThat(call("POST", "/api/users", "{\"nom\":\"Incomplet\"}", true).statusCode()).isEqualTo(400);

        var updated = call("PUT", path, """
                {"nom":"Acteur de test","email":"acteur@example.org","role":"ORGANISATEUR","statut":"ACTIF"}
                """, true);
        assertThat(updated.statusCode()).isEqualTo(200);
        assertThat(json.readTree(updated.body()).get("role").asString()).isEqualTo("ORGANISATEUR");
        var list = call("GET", "/api/users?role=ORGANISATEUR&statut=ACTIF", null, true);
        assertThat(json.readTree(list.body()).size()).isEqualTo(1);

        for (int i = 0; i < 2; i++) {
            assertThat(call("PATCH", path + "/status", "{\"statut\":\"INACTIF\"}", true).statusCode()).isEqualTo(200);
        }
        assertThat(outbox.findAll()).singleElement().satisfies(event -> {
            assertThat(event.getUtilisateurId()).isEqualTo(id);
            assertThat(event.getEventId()).isNotNull();
        });
        assertThat(call("DELETE", path, null, true).statusCode()).isEqualTo(204);
        assertThat(call("GET", path, null, true).statusCode()).isEqualTo(404);
        assertThat(call("GET", "/api/users", null, true).body()).isEqualTo("[]");
        assertThat(outbox.count()).isEqualTo(1);
    }


    @Test
    void restoresAdminSessionAndChecksCsrfOnWrites() throws Exception {
        var signedIn = signInAdmin();
        assertThat(signedIn.statusCode()).isEqualTo(200);
        String cookie = cookie(signedIn);
        assertThat(signedIn.headers().firstValue("Set-Cookie").orElseThrow()).contains("HttpOnly", "SameSite=Strict");
        var session = send("GET", "/api/users/session", null, cookie, null, null);
        assertThat(session.statusCode()).isEqualTo(200);
        assertThat(json.readTree(session.body()).get("username").asString()).isEqualTo("test-admin");
        assertThat(send("DELETE", "/api/users/session", null, cookie, null, null).statusCode()).isEqualTo(403);
        var csrf = json.readTree(session.body()).get("csrfToken").asString();
        assertThat(send("DELETE", "/api/users/session", null, cookie, csrf, null).statusCode()).isEqualTo(204);
        assertThat(send("GET", "/api/users/session", null, cookie, null, null).statusCode()).isEqualTo(401);
    }

    @Test
    void signsInPharmacistsAndRejectsDeactivatedAccounts() throws Exception {
        var registration = call("POST", "/api/users/pharmacists/register", """
                {"nom":"Pharmacien test","email":"pharmacy@example.org","pharmacieId":"ariana",
                 "password":"example-test-password"}
                """, false);
        assertThat(registration.statusCode()).isEqualTo(201);
        assertThat(registration.body()).doesNotContain("password");
        long id = json.readTree(registration.body()).get("id").asLong();
        String profile = "/api/users/" + id;
        try {
            var signedIn = call("POST", "/api/users/pharmacists/login", """
                    {"email":"pharmacy@example.org","password":"example-test-password"}
                    """, false);
            assertThat(signedIn.statusCode()).isEqualTo(200);
            String pharmacyCookie = cookie(signedIn);
            assertThat(send("GET", "/api/users/pharmacists/session", null, pharmacyCookie, null, null)
                    .body()).contains("ariana");
            assertThat(send("GET", "/api/users/suppliers/session", null, pharmacyCookie, null, null)
                    .statusCode()).isEqualTo(401);
            assertThat(send("GET", "/api/users", null, pharmacyCookie, null, null).statusCode()).isEqualTo(401);
            assertThat(call("PATCH", profile + "/status", "{\"statut\":\"INACTIF\"}", true).statusCode()).isEqualTo(200);
            assertThat(send("GET", "/api/users/pharmacists/session", null, pharmacyCookie, null, null)
                    .statusCode()).isEqualTo(401);
        } finally {
            users.deleteById(id);
            outbox.deleteAll();
        }
    }

    @Test
    void letsAnAdminSetTheLocalPasswordOfAnExistingProfile() throws Exception {
        var created = call("POST", "/api/users", """
                {"nom":"Fournisseur test","email":"supplier@example.org","role":"FOURNISSEUR","statut":"ACTIF"}
                """, true);
        assertThat(created.statusCode()).isEqualTo(201);
        long id = json.readTree(created.body()).get("id").asLong();
        String login = """
                {"email":"supplier@example.org","password":"new-test-password"}
                """;
        try {
            assertThat(call("POST", "/api/users/suppliers/login", login, false).statusCode()).isEqualTo(401);
            var updated = call("PUT", "/api/users/" + id, """
                    {"nom":"Fournisseur test","email":"supplier@example.org","role":"FOURNISSEUR",
                     "password":"new-test-password"}
                    """, true);
            assertThat(updated.statusCode()).isEqualTo(200);
            assertThat(updated.body()).doesNotContain("new-test-password");
            assertThat(call("POST", "/api/users/suppliers/login", login, false).statusCode()).isEqualTo(200);
        } finally {
            users.deleteById(id);
        }
    }

    private HttpResponse<String> signInAdmin() throws Exception {
        var basic = Base64.getEncoder().encodeToString("test-admin:test-only".getBytes(StandardCharsets.UTF_8));
        return send("POST", "/api/users/session", null, null, null, "Basic " + basic);
    }

    private String cookie(HttpResponse<String> response) {
        return response.headers().firstValue("Set-Cookie").orElseThrow().split(";", 2)[0];
    }

    private HttpResponse<String> call(String method, String path, String body, boolean authorized) throws Exception {
        if (authorized && adminCookie == null) {
            var session = signInAdmin();
            assertThat(session.statusCode()).isEqualTo(200);
            adminCookie = cookie(session);
            adminCsrf = json.readTree(session.body()).get("csrfToken").asString();
        }
        return send(method, path, body, authorized ? adminCookie : null, authorized ? adminCsrf : null, null);
    }

    private HttpResponse<String> send(String method, String path, String body, String cookie, String csrf,
            String authorization) throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
                .method(method, body == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(body));
        if (body != null) request.header("Content-Type", "application/json");
        if (cookie != null) request.header("Cookie", cookie);
        if (csrf != null) request.header("X-CSRF-TOKEN", csrf);
        if (authorization != null) request.header("Authorization", authorization);
        return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }
}
