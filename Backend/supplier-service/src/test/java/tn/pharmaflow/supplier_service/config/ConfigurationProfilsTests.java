package tn.pharmaflow.supplier_service.config;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

import static org.junit.jupiter.api.Assertions.*;

class ConfigurationProfilsTests {
    private final ApplicationContextRunner contexte = new ApplicationContextRunner()
            .withInitializer(new ConfigDataApplicationContextInitializer());

    @Test
    void reserveLeFichierEnvEtLesChangementsDeSchemaAuDeveloppement() {
        contexte.withPropertyValues("spring.profiles.active=dev").run(application -> {
            assertNull(application.getStartupFailure());
            var environnement = application.getEnvironment();
            assertEquals("update", environnement.getProperty("spring.jpa.hibernate.ddl-auto"));
            assertEquals("optional:file:.env[.properties]", environnement.getProperty("spring.config.import"));
            assertEquals("OFF", environnement.getProperty("logging.level.org.hibernate.orm.jdbc.bind"));
        });
    }

    @Test
    void laProductionUtiliseLesVariablesExternesSansImporterLeFichierLocal() {
        contexte.withPropertyValues("spring.profiles.active=prod",
                "DB_URL=jdbc:mysql://mysql-externe:3306/supplier_db",
                "DB_USERNAME=compte_test", "DB_PASSWORD=valeur_fictive_test")
                .run(application -> {
                    assertNull(application.getStartupFailure());
                    var environnement = application.getEnvironment();
                    assertNull(environnement.getProperty("spring.config.import"),
                            "Le profil prod ne doit pas importer le fichier .env local.");
                    assertEquals("validate", environnement.getProperty("spring.jpa.hibernate.ddl-auto"));
                    assertEquals("jdbc:mysql://mysql-externe:3306/supplier_db",
                            environnement.getProperty("spring.datasource.url"));
                    assertEquals("compte_test", environnement.getProperty("spring.datasource.username"));
                    assertEquals("valeur_fictive_test", environnement.getProperty("spring.datasource.password"));
                    assertEquals("OFF", environnement.getProperty("logging.level.org.hibernate.SQL"));
                    assertEquals("OFF", environnement.getProperty("logging.level.org.hibernate.orm.jdbc.bind"));
                });
    }

    @Test
    void sansProfilLeSchemaNestJamaisModifieEtLeFichierLocalNestPasImporte() {
        contexte.withPropertyValues("spring.profiles.active=").run(application -> {
            assertNull(application.getStartupFailure());
            assertEquals("validate", application.getEnvironment().getProperty("spring.jpa.hibernate.ddl-auto"));
            assertNull(application.getEnvironment().getProperty("spring.config.import"));
        });
    }
}
