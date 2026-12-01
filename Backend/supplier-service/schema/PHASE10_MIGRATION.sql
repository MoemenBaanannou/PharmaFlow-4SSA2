-- Tables TECHNIQUES, pas de nouvelles entites metier principales.
-- Appliquer manuellement avant un demarrage prod (ddl-auto=validate).
-- Les deux tables sont creees automatiquement uniquement avec dev/update.
USE supplier_db;
CREATE TABLE IF NOT EXISTS supplier_outbox (
    id BINARY(16) NOT NULL PRIMARY KEY,
    offre_id BINARY(16) NOT NULL,
    payload LONGTEXT NOT NULL,
    etat ENUM('BLOQUE','EN_ATTENTE','PUBLIE') NOT NULL,
    tentatives INT NOT NULL,
    cree_le DATETIME(6) NOT NULL,
    prochaine_tentative DATETIME(6) NOT NULL,
    publie_le DATETIME(6) NULL,
    version BIGINT NOT NULL,
    INDEX ix_outbox_reprise (etat, prochaine_tentative)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS supplier_inbox (
    id BINARY(16) NOT NULL PRIMARY KEY,
    commande_id BINARY(16) NOT NULL,
    empreinte VARCHAR(64) NOT NULL,
    traite_le DATETIME(6) NOT NULL,
    version BIGINT NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Pas de FK de l'outbox vers l'offre : un evenement commis doit survivre a sa suppression.
-- IF NOT EXISTS n'est pas un outil d'evolution : comparer le schema existant avant deploiement.
