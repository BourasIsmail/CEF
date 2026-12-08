-- Locaux des centres : nouveaux types d'espaces (l'ordre d'affichage suit `position`)
UPDATE space_type SET name_ar = 'فضاء الأطفال 1', name_fr = 'Espace enfants 1' WHERE code = 'CHILDREN';
INSERT INTO space_type (code, name_ar, name_fr, position, requires_specification) VALUES
    ('CHILDREN_2',     'فضاء الأطفال 2',          'Espace enfants 2',              11, FALSE),
    ('NURSERY',        'حضانة',                    'Crèche',                        12, FALSE),
    ('KINDERGARTEN_1', 'روض الأطفال 1',            'Jardin d''enfants 1',           13, FALSE),
    ('KINDERGARTEN_2', 'روض الأطفال 2',            'Jardin d''enfants 2',           14, FALSE),
    ('LITERACY',       'فضاء محو الأمية',          'Espace d''alphabétisation',     15, FALSE),
    ('MULTIPURPOSE',   'قاعة متعددة التخصصات',     'Salle polyvalente',             16, FALSE);
UPDATE space_type SET position = 17 WHERE code = 'SOCIAL_ASSISTANCE';
UPDATE space_type SET position = 18 WHERE code = 'SOCIAL_INCUBATOR';
UPDATE space_type SET position = 19 WHERE code = 'OTHER';

-- Bénéficiaire : précisions « autre » (pièce d'identité, catégorie, pays d'origine)
ALTER TABLE beneficiary
    ADD COLUMN id_document_other_text VARCHAR(255) NULL AFTER id_document_number,
    ADD COLUMN other_category_text    VARCHAR(255) NULL AFTER is_vulnerable_woman,
    ADD COLUMN origin_country_other_text VARCHAR(255) NULL AFTER origin_country;

-- « وضعية هجرة غير نظامية » supprimée : reprise en « مهاجر غير نظامي »
UPDATE beneficiary SET migration_status = 'IRREGULAR' WHERE migration_status = 'IRREGULAR_MIGRATION_SITUATION';
ALTER TABLE beneficiary DROP CHECK ck_beneficiary_migration;
ALTER TABLE beneficiary ADD CONSTRAINT ck_beneficiary_migration CHECK (migration_status IS NULL OR migration_status IN
    ('REGULAR', 'IRREGULAR', 'REFUGEE', 'ASYLUM_SEEKER', 'OTHER'));
