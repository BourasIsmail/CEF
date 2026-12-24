-- V18 : changement de mot de passe obligatoire (première connexion / réinitialisation) et renouvellement périodique.
-- Les comptes existants gardent leur mot de passe : l'horloge des 6 mois démarre à la date de cette migration.
ALTER TABLE app_user
    ADD COLUMN must_change_password BOOLEAN     NOT NULL DEFAULT FALSE AFTER locked_until,
    ADD COLUMN password_changed_at  DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) AFTER must_change_password;
