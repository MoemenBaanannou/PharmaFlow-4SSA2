-- Creates claims_db (if missing) and its tables, in one psql session (the password is asked once).
-- Usage, from Backend/claims-returns-service:
--   psql -h localhost -p 5432 -U postgres -d postgres -f database/setup.sql
\set ON_ERROR_STOP on
SELECT 'CREATE DATABASE claims_db' WHERE NOT EXISTS (SELECT FROM pg_database WHERE datname = 'claims_db')\gexec
\connect claims_db
SELECT EXISTS (SELECT FROM pg_tables WHERE schemaname = 'public' AND tablename = 'reclamation') AS deja_cree \gset
\if :deja_cree
  \echo 'claims_db already has its tables: nothing to create.'
\else
  \ir claims_db.sql
\endif
\echo ''
\echo 'Tables in claims_db:'
\dt
