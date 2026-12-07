package tn.pharmaflow.supplier_service.security;

import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import com.sun.net.httpserver.HttpServer;
import com.nimbusds.jose.JOSEObjectType;
import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;
import tn.pharmaflow.supplier_service.dto.offre.OffreProduitRequestDTO;
import tn.pharmaflow.supplier_service.dto.reservation.ReservationOffreRequestDTO;
import tn.pharmaflow.supplier_service.entity.OffreProduit;
import tn.pharmaflow.supplier_service.messaging.outbox.OutboxRepository;
import tn.pharmaflow.supplier_service.repository.OffreProduitRepository;
import tn.pharmaflow.supplier_service.repository.ReservationOffreRepository;
import tn.pharmaflow.supplier_service.service.OffreProduitService;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class JwtSecurityIntegrationTests {
    // Signature et verification RSA reelles; serveur de cles et emetteur SIMULES.
    private static final RSAKey cle;
    private static final HttpServer jwks;
    private static final String issuer;
    private static final java.util.concurrent.atomic.AtomicInteger statutCles = new java.util.concurrent.atomic.AtomicInteger(200);
    static {
        try {
            cle = new RSAKeyGenerator(2048).keyID("phase12-ephemere").generate();
            jwks = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            issuer = "http://127.0.0.1:" + jwks.getAddress().getPort();
            jwks.createContext("/certs", requete -> {
                byte[] contenu = new JWKSet(cle.toPublicJWK()).toString().getBytes(StandardCharsets.UTF_8);
                requete.getResponseHeaders().set("Content-Type", "application/json");
                requete.sendResponseHeaders(statutCles.get(), contenu.length);
                try (var sortie = requete.getResponseBody()) { sortie.write(contenu); }
            });
            jwks.start();
        } catch (Exception exception) { throw new ExceptionInInitializerError(exception); }
    }
    @DynamicPropertySource static void configurer(DynamicPropertyRegistry proprietes) {
        proprietes.add("supplier.security.issuer-uri", () -> issuer);
        proprietes.add("supplier.security.jwk-set-uri", () -> issuer + "/certs");
        proprietes.add("supplier.security.cors-allowed-origins", () -> "https://frontend.test");
    }
    @AfterAll static void arreterCles() { jwks.stop(0); }
    @Autowired MockMvc mvc;
    @Autowired JsonMapper json;
    @Autowired OffreProduitService offres;
    @Autowired OffreProduitRepository offreRepository;
    @Autowired ReservationOffreRepository reservationRepository;
    @Autowired private OutboxRepository outboxRepository;
    @Autowired PlatformTransactionManager transactions;
    @Autowired Clock horloge;
    private final UUID fournisseur = UUID.randomUUID();
    private final Set<UUID> proprietaires = new HashSet<>(Set.of(fournisseur));

    @AfterEach void nettoyer() {
        statutCles.set(200);
        new TransactionTemplate(transactions).executeWithoutResult(statut -> {
            for (UUID proprietaire : proprietaires) {
                for (var offre : offreRepository.findByFournisseurUserId(proprietaire)) {
                    reservationRepository.deleteAll(reservationRepository.findByOffre_Id(offre.getId()));
                    outboxRepository.deleteAll(outboxRepository.findByOffreId(offre.getId()));
                    reservationRepository.flush(); offreRepository.delete(offre); offreRepository.flush();
                }
            }
        });
    }
    private JWTClaimsSet.Builder claims() {
        return new JWTClaimsSet.Builder().issuer(issuer).audience("supplier-tests").subject("sujet-keycloak-distinct")
                .issueTime(Date.from(Instant.now())).expirationTime(Date.from(Instant.now().plusSeconds(300)));
    }
    private String signer(JWTClaimsSet.Builder claims, RSAKey signature) throws Exception {
        var token = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).type(JOSEObjectType.JWT)
                .keyID(cle.getKeyID()).build(), claims.build());
        token.sign(new RSASSASigner(signature)); return "Bearer " + token.serialize();
    }
    private String signer(JWTClaimsSet.Builder claims) throws Exception { return signer(claims, cle); }
    private String humain(String role) throws Exception {
        return signer(claims().claim("realm_access", Map.of("roles", List.of(role)))
                .claim("fournisseur_user_id", fournisseur.toString()));
    }
    private String technique(String client, String scope) throws Exception {
        return signer(claims().subject("service-account-non-uuid").claim("azp", client).claim("scope", scope));
    }
    private OffreProduit offre() {
        return offres.creerOffre(tn.pharmaflow.supplier_service.testconfig.IdsTest.medicament(), fournisseur, new BigDecimal("12.50"), "TND", 100);
    }
    private String creation() throws Exception {
        return json.writeValueAsString(new OffreProduitRequestDTO(tn.pharmaflow.supplier_service.testconfig.IdsTest.medicament(), new BigDecimal("10"), "TND", 100));
    }
    @Test void sansJwtRetourne401StructureSansDetails() throws Exception {
        mvc.perform(get("/api/offres")).andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", "Bearer"))
                .andExpect(jsonPath("$.status").value(401)).andExpect(jsonPath("$.timestamp").exists())
                .andExpect(jsonPath("$.path").value("/api/offres")).andExpect(jsonPath("$.trace").doesNotExist());
    }
    @Test void jwtMalformeEstRefuse() throws Exception {
        mvc.perform(get("/api/offres").header("Authorization", "Bearer invalide"))
                .andExpect(status().isUnauthorized());
    }
    @Test void jwtExpireEstRefuse() throws Exception {
        mvc.perform(get("/api/offres").header("Authorization", signer(claims()
                .issueTime(Date.from(Instant.now().minusSeconds(7200)))
                .expirationTime(Date.from(Instant.now().minusSeconds(3600)))))).andExpect(status().isUnauthorized());
    }
    @Test void mauvaiseAudienceEstRefusee() throws Exception {
        mvc.perform(get("/api/offres").header("Authorization", signer(claims().audience("autre-service"))))
                .andExpect(status().isUnauthorized());
    }
    @Test void mauvaisIssuerEstRefuse() throws Exception {
        mvc.perform(get("/api/offres").header("Authorization", signer(claims().issuer("https://autre.test"))))
                .andExpect(status().isUnauthorized());
    }
    @Test void jwtPasEncoreValideEstRefuse() throws Exception {
        mvc.perform(get("/api/offres").header("Authorization", signer(claims()
                .notBeforeTime(Date.from(Instant.now().plusSeconds(3600)))))).andExpect(status().isUnauthorized());
    }
    @Test void absenceExpirationEstRefusee() throws Exception {
        mvc.perform(get("/api/offres").header("Authorization", signer(claims().expirationTime(null))))
                .andExpect(status().isUnauthorized());
    }
    @Test void signatureDuneAutreCleEstRefusee() throws Exception {
        mvc.perform(get("/api/offres").header("Authorization", signer(claims(), new RSAKeyGenerator(2048).generate())))
                .andExpect(status().isUnauthorized());
    }
    @Test void clesIndisponiblesNePermettentJamaisUneAuthentification() throws Exception {
        statutCles.set(503);
        var jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID("cle-inconnue").build(), claims().build());
        jwt.sign(new RSASSASigner(cle));
        mvc.perform(get("/api/offres").header("Authorization", "Bearer " + jwt.serialize()))
                .andExpect(status().isUnauthorized()).andExpect(jsonPath("$.status").value(401));
    }
    @Test void fournisseurCreeAvecIdentiteSigneeDistincteDuSub() throws Exception {
        mvc.perform(post("/api/offres").header("Authorization", humain("FOURNISSEUR"))
                .contentType(MediaType.APPLICATION_JSON).content(creation())).andExpect(status().isCreated())
                .andExpect(jsonPath("$.fournisseurUserId").value(fournisseur.toString())).andExpect(header().exists("ETag"));
    }
    @Test void subUuidNeRemplaceJamaisLeClaimFournisseurAbsent() throws Exception {
        String token = signer(claims().subject(fournisseur.toString()).claim("realm_access", Map.of("roles", List.of("FOURNISSEUR"))));
        mvc.perform(post("/api/offres").header("Authorization", token).contentType(MediaType.APPLICATION_JSON).content(creation()))
                .andExpect(status().isForbidden());
    }
    @Test void claimFournisseurMalformeEstRefuse() throws Exception {
        String token = signer(claims().claim("fournisseur_user_id", "1-1-1-1-1")
                .claim("realm_access", Map.of("roles", List.of("FOURNISSEUR"))));
        mvc.perform(post("/api/offres").header("Authorization", token).contentType(MediaType.APPLICATION_JSON).content(creation()))
                .andExpect(status().isForbidden());
    }
    @Test void pharmacienEtAdminNePeuventPasEcrireUneOffre() throws Exception {
        for (String role : List.of("PHARMACIEN", "ADMINISTRATEUR")) {
            mvc.perform(post("/api/offres").header("Authorization", humain(role))
                    .contentType(MediaType.APPLICATION_JSON).content(creation())).andExpect(status().isForbidden());
        }
    }
    @Test void fournisseurNonProprietaireEstRefuseSansModifierLeStock() throws Exception {
        var offre = offre(); UUID autre = UUID.randomUUID(); proprietaires.add(autre);
        String token = signer(claims().claim("fournisseur_user_id", autre.toString())
                .claim("realm_access", Map.of("roles", List.of("FOURNISSEUR"))));
        mvc.perform(put("/api/offres/{id}", offre.getId()).header("Authorization", token).header("If-Match", "\"0\"")
                .contentType(MediaType.APPLICATION_JSON).content("{\"prixUnitaire\":20,\"devise\":\"TND\",\"quantiteDisponible\":1}"))
                .andExpect(status().isForbidden());
        assertEquals(100, offres.consulterOffre(offre.getId()).getQuantiteDisponible());
    }
    @Test void proprietaireModifieAvecEtagPuisRefuseLaVersionDepassee() throws Exception {
        var offre = offre(); String token = humain("FOURNISSEUR");
        mvc.perform(put("/api/offres/{id}", offre.getId()).header("Authorization", token).header("If-Match", "\"0\"")
                .contentType(MediaType.APPLICATION_JSON).content("{\"prixUnitaire\":20,\"devise\":\"TND\",\"quantiteDisponible\":90}"))
                .andExpect(status().isOk()).andExpect(header().string("ETag", "\"1\""));
        mvc.perform(delete("/api/offres/{id}", offre.getId()).header("Authorization", token).header("If-Match", "\"0\""))
                .andExpect(status().isPreconditionFailed());
        mvc.perform(delete("/api/offres/{id}", offre.getId()).header("Authorization", token)).andExpect(status().isBadRequest());
        assertEquals(90, offres.consulterOffre(offre.getId()).getQuantiteDisponible());
    }
    @Test void identiteDansJsonOuHeaderNePeutPasUsurperLeProprietaire() throws Exception {
        String corps = creation().replaceFirst("\\{", "{\"fournisseurUserId\":\"" + UUID.randomUUID() + "\",");
        mvc.perform(post("/api/offres").header("Authorization", humain("FOURNISSEUR"))
                .contentType(MediaType.APPLICATION_JSON).content(corps)).andExpect(status().isBadRequest());
        mvc.perform(post("/api/offres").header("X-Fournisseur-Id", fournisseur.toString())
                .contentType(MediaType.APPLICATION_JSON).content(creation())).andExpect(status().isUnauthorized());
    }
    @Test void orderAutoriseReserveEtLibereSansDoubleRestitution() throws Exception {
        var offre = offre(); String token = technique("order-tests", "supplier.reservations.write");
        var requete = new ReservationOffreRequestDTO(offre.getId(), UUID.randomUUID(), 20, UUID.randomUUID().toString(),
                LocalDateTime.now(horloge).plusHours(1));
        String contenu = json.writeValueAsString(requete);
        var reponse = mvc.perform(post("/api/reservations").header("Authorization", token)
                .contentType(MediaType.APPLICATION_JSON).content(contenu)).andExpect(status().isCreated()).andReturn();
        UUID id = UUID.fromString(json.readTree(reponse.getResponse().getContentAsString()).get("id").stringValue());
        mvc.perform(post("/api/reservations").header("Authorization", token).contentType(MediaType.APPLICATION_JSON).content(contenu))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.id").value(id.toString()));
        assertEquals(80, offres.consulterOffre(offre.getId()).getQuantiteDisponible());
        for (int i = 0; i < 2; i++) mvc.perform(post("/api/reservations/{id}/liberation", id).header("Authorization", token))
                .andExpect(status().isOk());
        assertEquals(100, offres.consulterOffre(offre.getId()).getQuantiteDisponible());
    }
    @Test void clientNonAutoriseOuScopeInsuffisantNeReservePas() throws Exception {
        var offre = offre();
        for (String token : List.of(technique("inconnu", "supplier.reservations.write"),
                technique("order-tests", "supplier.reservations.read"), humain("FOURNISSEUR"), humain("PHARMACIEN"))) {
            mvc.perform(post("/api/offres/{id}/reservations", offre.getId()).header("Authorization", token)
                    .contentType(MediaType.APPLICATION_JSON).content("{}"))
                    .andExpect(status().isForbidden());
        }
        assertEquals(100, offres.consulterOffre(offre.getId()).getQuantiteDisponible());
    }
    @Test void emergencyPeutLireMaisPasReserver() throws Exception {
        String token = technique("emergency-tests", "supplier.offres.read supplier.reservations.write");
        mvc.perform(get("/api/offres").header("Authorization", token)).andExpect(status().isOk());
        mvc.perform(get("/api/reservations").header("Authorization", token)).andExpect(status().isForbidden());
        mvc.perform(post("/api/reservations").header("Authorization", token).contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isForbidden());
    }
    @Test void supervisionEtDocumentationSontProtegees() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk()).andExpect(jsonPath("$.details").doesNotExist());
        for (String chemin : List.of("/actuator/info", "/openapi.json")) {
            mvc.perform(get(chemin)).andExpect(status().isUnauthorized());
            mvc.perform(get(chemin).header("Authorization", humain("FOURNISSEUR"))).andExpect(status().isForbidden());
            mvc.perform(get(chemin).header("Authorization", humain("ADMINISTRATEUR"))).andExpect(status().isOk());
        }
        mvc.perform(get("/actuator/info").header("Authorization", technique("monitoring-tests", "supplier.monitoring.read")))
                .andExpect(status().isOk());
    }
    @Test void preflightCorsAccepteSeulementOrigineExpliciteEtExposeEtag() throws Exception {
        mvc.perform(options("/api/offres").header("Origin", "https://frontend.test")
                .header("Access-Control-Request-Method", "PUT").header("Access-Control-Request-Headers", "authorization,if-match"))
                .andExpect(status().isOk()).andExpect(header().string("Access-Control-Allow-Origin", "https://frontend.test"));
        mvc.perform(options("/api/offres").header("Origin", "https://intrus.test")
                .header("Access-Control-Request-Method", "GET")).andExpect(status().isForbidden());
        mvc.perform(get("/api/offres").header("Origin", "https://frontend.test").header("Authorization", humain("PHARMACIEN")))
                .andExpect(status().isOk()).andExpect(header().string("Access-Control-Expose-Headers", "ETag, Location"));
    }
    @Test void sessionOuBasicNeRemplacePasUnJwt() throws Exception {
        var resultat = mvc.perform(get("/api/offres").header("Authorization", humain("PHARMACIEN")))
                .andExpect(status().isOk()).andExpect(cookie().doesNotExist("JSESSIONID")).andReturn();
        assertNull(resultat.getRequest().getSession(false));
        mvc.perform(get("/api/offres").header("Authorization", "Basic Zm9vOmJhcg==")).andExpect(status().isUnauthorized());
    }
}
