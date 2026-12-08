CREATE TABLE IF NOT EXISTS notifications_urgence (
    event_id UUID PRIMARY KEY,
    demande_id BIGINT NOT NULL,
    medicament_id BIGINT NOT NULL,
    quantite INTEGER NOT NULL,
    date_creation TIMESTAMP WITH TIME ZONE NOT NULL
);
