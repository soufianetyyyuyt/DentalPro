USE dentagest;

CREATE TABLE IF NOT EXISTS rdv (
                                   id_rdv        BIGINT NOT NULL AUTO_INCREMENT,
                                   dossier_id    BIGINT NOT NULL,
                                   date_heure    DATETIME NOT NULL,
                                   duree_minutes INT NOT NULL DEFAULT 30,
                                   statut        ENUM('EN_ATTENTE','CONFIRME','ANNULE') NOT NULL DEFAULT 'EN_ATTENTE',
    motif         VARCHAR(255) NOT NULL,
    CONSTRAINT pk_rdv PRIMARY KEY (id_rdv),
    CONSTRAINT fk_rdv_dossier FOREIGN KEY (dossier_id)
    REFERENCES dossiers_medicaux (id_dossier) ON DELETE CASCADE,
    CONSTRAINT chk_rdv_duree CHECK (duree_minutes > 0)
    );