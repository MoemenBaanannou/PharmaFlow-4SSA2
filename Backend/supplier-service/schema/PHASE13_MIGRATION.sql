-- PHASE 13 : alignement sur le contrat reel de Pharmacy Inventory.
-- medicament_id_externe passe de BINARY(16) (UUID) a BIGINT (id Long d'Inventory).
-- Appliquer manuellement avant un demarrage prod (ddl-auto=validate).
-- Toujours aucune cle etrangere vers la base d'Inventory : seule la valeur est conservee.
USE supplier_db;

-- 1. Verifier qu'aucune offre existante n'utilise encore un identifiant UUID.
--    Un UUID ne peut pas etre converti en id Long : il faut d'abord retrouver le
--    medicament correspondant chez Inventory. Si ce compte n'est pas 0, NE PAS continuer.
SELECT COUNT(*) AS offres_a_reprendre_manuellement FROM offre_produit;

-- 2. Base sans offre (cas actuel) : changer le type de la colonne.
ALTER TABLE offre_produit
    MODIFY COLUMN medicament_id_externe BIGINT NOT NULL;

-- 3. Rappel de la regle portee par l'entite : identifiant strictement positif.
ALTER TABLE offre_produit
    ADD CONSTRAINT ck_offre_medicament_positif CHECK (medicament_id_externe > 0);
