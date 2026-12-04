-- ============================================================================
-- V14 : changements demandés par le client
--   1. notes sans modules : la moyenne des modules, la note de l'examen final et la moyenne générale sont SAISIES ;
--      les filières n'ont plus de modules ; la décision exceptionnelle est supprimée ;
--   2. le coordonnateur pédagogique est supprimé (ses fiches deviennent « إطار إداري ») ;
--   3. type de handicap « إعاقة مركبة » (MULTIPLE) ;
--   4. la catégorie « وضعية اجتماعية أخرى » devient « امرأة في وضعية هشة » (booléen, sans texte libre) ;
--   5. la pièce n° 5 d'une demande de filière se compose de deux fichiers.
-- ============================================================================

-- ---------------------------------------------------------------- 1. notes sans modules
DROP TABLE module_grade;

-- Enseignement : on ne garde plus que « filière entière » (une ligne par employé, saison et filière).
DELETE t1 FROM employee_teaching t1
    JOIN employee_teaching t2
      ON t1.employee_id = t2.employee_id AND t1.season_id = t2.season_id AND t1.filiere_id = t2.filiere_id AND t1.id > t2.id;
ALTER TABLE employee_teaching DROP FOREIGN KEY fk_employee_teaching_module;
ALTER TABLE employee_teaching DROP COLUMN module_id;

DROP TABLE module;

-- Plus de décision exceptionnelle de réussite.
ALTER TABLE exam_session DROP CHECK ck_exam_session_exceptional;
ALTER TABLE exam_session
    DROP COLUMN exceptional_pass,
    DROP COLUMN exceptional_pass_reason,
    DROP COLUMN exceptional_pass_by;

-- ---------------------------------------------------------------- 2. coordonnateur pédagogique supprimé
UPDATE employee SET employee_type = 'ADMINISTRATIVE' WHERE employee_type = 'PEDAGOGICAL_COORDINATOR';
ALTER TABLE employee DROP CHECK ck_employee_coordinator_scope;
ALTER TABLE employee DROP CHECK ck_employee_type;
ALTER TABLE employee ADD CONSTRAINT ck_employee_type CHECK (employee_type IN
    ('PEDAGOGICAL', 'CENTER_DIRECTOR', 'ADMINISTRATIVE', 'GUEST_TRAINER'));

-- ---------------------------------------------------------------- 3 et 4. bénéficiaires
ALTER TABLE beneficiary ADD COLUMN is_vulnerable_woman BOOLEAN NOT NULL DEFAULT FALSE AFTER origin_country;
UPDATE beneficiary SET is_vulnerable_woman = TRUE WHERE other_social_situation_text IS NOT NULL;

ALTER TABLE beneficiary DROP INDEX idx_beneficiary_category;
ALTER TABLE beneficiary DROP COLUMN stat_category;
ALTER TABLE beneficiary DROP CHECK ck_beneficiary_other_social;
ALTER TABLE beneficiary DROP COLUMN other_social_situation_text;

-- Catégorie statistique unique, par priorité : MIGRANT > DISABLED > OTHER (« النساء في وضعية هشة ») > REMAINING.
ALTER TABLE beneficiary ADD COLUMN stat_category VARCHAR(10) GENERATED ALWAYS AS (
    CASE
        WHEN migration_status IS NOT NULL THEN 'MIGRANT'
        WHEN disability_type IS NOT NULL THEN 'DISABLED'
        WHEN is_vulnerable_woman THEN 'OTHER'
        ELSE 'REMAINING'
    END) STORED AFTER is_vulnerable_woman;
ALTER TABLE beneficiary ADD INDEX idx_beneficiary_category (stat_category);

ALTER TABLE beneficiary DROP CHECK ck_beneficiary_disability;
ALTER TABLE beneficiary ADD CONSTRAINT ck_beneficiary_disability CHECK (disability_type IS NULL OR disability_type IN
    ('MOTOR', 'AUDITORY', 'VISUAL', 'INTELLECTUAL', 'MULTIPLE', 'OTHER'));

-- ---------------------------------------------------------------- 5. pièces des demandes : plusieurs fichiers par pièce
ALTER TABLE request_document_type ADD COLUMN files TINYINT NOT NULL DEFAULT 1 AFTER mandatory;
UPDATE request_document_type SET files = 2 WHERE code = 'PARTNERSHIP_AGREEMENT';

ALTER TABLE request_document ADD COLUMN slot SMALLINT NOT NULL DEFAULT 1 AFTER document_type_id;
ALTER TABLE request_document ADD UNIQUE KEY uk_request_document_slot (request_id, document_type_id, slot);
ALTER TABLE request_document DROP INDEX uk_request_document;
