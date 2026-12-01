package tn.pharmaflow.supplier_service.controller;

import java.lang.reflect.Parameter;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.core.io.ClassPathResource;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ValueConstants;
import org.springframework.web.servlet.mvc.method.annotation.RequestMappingHandlerMapping;
import tools.jackson.databind.json.JsonMapper;
import tn.pharmaflow.supplier_service.dto.erreur.ApiErrorDTO;
import tn.pharmaflow.supplier_service.dto.offre.DisponibiliteOffreResponseDTO;
import tn.pharmaflow.supplier_service.dto.offre.OffreProduitRequestDTO;
import tn.pharmaflow.supplier_service.dto.offre.OffreProduitResponseDTO;
import tn.pharmaflow.supplier_service.dto.offre.OffreProduitUpdateDTO;
import tn.pharmaflow.supplier_service.dto.reservation.ReservationOffreRequestDTO;
import tn.pharmaflow.supplier_service.dto.reservation.ReservationOffreResponseDTO;
import tn.pharmaflow.supplier_service.dto.reservation.ReservationOffreCreationDTO;
import tn.pharmaflow.supplier_service.dto.reservation.ReservationOffreUpdateDTO;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static tn.pharmaflow.supplier_service.security.IdentitesTest.administrateur;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("dev")
class OpenApiContractTests {
    @Autowired private MockMvc mvc;
    @Autowired private JsonMapper json;
    @Autowired @Qualifier("requestMappingHandlerMapping")
    private RequestMappingHandlerMapping routes;

    @Test
    void publieLeContratSecuriseSansPretendreQueKeycloakEtInventoryReelsSontIntegres() throws Exception {
        mvc.perform(get("/openapi.json").with(administrateur())).andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("application/json"))
                .andExpect(jsonPath("$.openapi").value("3.0.3"))
                .andExpect(jsonPath("$['x-inventory-contract'].realCommunicationVerified").value(false))
                .andExpect(jsonPath("$.components.securitySchemes.BearerJwt.scheme").value("bearer"));
    }

    @Test
    void documenteExactementLesOperationsMetierEtLeursParametres() throws Exception {
        Map<String, Object> chemins = objet(document().get("paths"));
        Set<String> documentees = new HashSet<>();
        Set<String> operationIds = new HashSet<>();
        chemins.entrySet().stream().filter(entree -> entree.getKey().startsWith("/api/"))
                .forEach(entree -> objet(entree.getValue()).forEach((methode, valeur) -> {
            Map<String, Object> operation = objet(valeur);
            documentees.add(methode.toUpperCase() + " " + entree.getKey());
            assertTrue(operationIds.add((String) operation.get("operationId")));
            assertFalse(((String) operation.get("description")).isBlank());
            assertFalse(objet(operation.get("responses")).isEmpty());
        }));
        Set<String> implementees = new HashSet<>();
        routes.getHandlerMethods().forEach((mapping, gestionnaire) -> {
            if (gestionnaire.getBeanType() != OffreProduitController.class
                    && gestionnaire.getBeanType() != ReservationOffreController.class) {
                return;
            }
            mapping.getPatternValues().forEach(chemin -> mapping.getMethodsCondition().getMethods().forEach(methode -> {
                implementees.add(methode.name() + " " + chemin);
                Map<String, Object> operation = objet(objet(chemins.get(chemin)).get(methode.name().toLowerCase()));
                @SuppressWarnings("unchecked")
                List<Map<String, Object>> parametres = (List<Map<String, Object>>) operation.getOrDefault("parameters", List.of());
                for (Parameter parametre : gestionnaire.getMethod().getParameters()) {
                    PathVariable path = parametre.getAnnotation(PathVariable.class);
                    RequestHeader header = parametre.getAnnotation(RequestHeader.class);
                    RequestParam query = parametre.getAnnotation(RequestParam.class);
                    if (path != null) {
                        verifierParametre(parametres, nom(path.name(), path.value(), parametre), "path", true);
                    } else if (header != null) {
                        verifierParametre(parametres, nom(header.name(), header.value(), parametre), "header", header.required());
                    } else if (query != null) {
                        verifierParametre(parametres, nom(query.name(), query.value(), parametre), "query",
                                query.required() && ValueConstants.DEFAULT_NONE.equals(query.defaultValue()));
                    }
                }
                if (methode.name().equals("POST") || methode.name().equals("PUT")
                        || methode.name().equals("PATCH") || methode.name().equals("DELETE")) {
                    assertEquals(true, operation.get("x-requires-server-principal"));
                }
            }));
        });
        assertEquals(21, implementees.size());
        assertEquals(implementees, documentees);
    }

    @Test
    void lesSchemasRespectentLesChampsDesDtoEtLeFormatLocalDeLexpiration() throws Exception {
        Map<String, Object> schemas = objet(objet(document().get("components")).get("schemas"));
        for (Class<?> dto : List.of(OffreProduitRequestDTO.class, OffreProduitUpdateDTO.class,
                OffreProduitResponseDTO.class, DisponibiliteOffreResponseDTO.class,
                ReservationOffreRequestDTO.class, ReservationOffreResponseDTO.class,
                ReservationOffreCreationDTO.class, ReservationOffreUpdateDTO.class, ApiErrorDTO.class)) {
            Set<String> champs = new HashSet<>();
            for (var composant : dto.getRecordComponents()) {
                champs.add(composant.getName());
            }
            Map<String, Object> schema = objet(schemas.get(dto.getSimpleName()));
            assertEquals(champs, objet(schema.get("properties")).keySet(), dto.getSimpleName());
            assertEquals(champs, new HashSet<>((List<?>) schema.get("required")), dto.getSimpleName());
        }
        assertFalse(objet(schemas.get("ExpirationLocale")).containsKey("format"),
                "Un LocalDateTime sans offset ne doit pas etre annonce au format RFC 3339 date-time.");
    }

    private void verifierParametre(List<Map<String, Object>> parametres, String nom, String position, boolean requis) {
        Map<String, Object> documente = parametres.stream()
                .filter(p -> nom.equals(p.get("name")) && position.equals(p.get("in")))
                .findFirst().orElseThrow(() -> new AssertionError("Parametre non documente: " + position + " " + nom));
        assertEquals(requis, documente.get("required"));
        assertNotNull(documente.get("schema"));
    }

    private String nom(String nom, String valeur, Parameter parametre) {
        return !nom.isBlank() ? nom : !valeur.isBlank() ? valeur : parametre.getName();
    }

    private Map<String, Object> document() throws Exception {
        try (var flux = new ClassPathResource("static/openapi.json").getInputStream()) {
            return objet(json.readValue(flux, Map.class));
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> objet(Object valeur) {
        assertInstanceOf(Map.class, valeur);
        return (Map<String, Object>) valeur;
    }
}
