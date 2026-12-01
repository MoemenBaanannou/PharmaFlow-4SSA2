-- Migration MANUELLE de l'ancien schema vers la phase 9, une seule fois.
-- Verifier d'abord information_schema.columns : ne pas executer les ADD COLUMN
-- si Hibernate dev a deja ajoute ces colonnes. Aucun demarrage automatique ne lit ce fichier.
-- Sauvegarder et appliquer selon la procedure de deploiement retenue par le groupe.
USE supplier_db;
ALTER TABLE reservation_offre
    ADD COLUMN quantite_initiale INT NULL,
    ADD COLUMN supprime_le DATETIME(6) NULL;

-- Les anciennes reservations n'etaient pas modifiables : leur quantite est celle de creation.
UPDATE reservation_offre SET quantite_initiale = quantite WHERE quantite_initiale IS NULL;
