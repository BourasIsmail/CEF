-- Supprime UNIQUEMENT le jeu de démonstration (centres CAS-01..03, MOH-01, RAB-01, bénéficiaires 1-20,
-- employés 1-5 et leurs dépendances). À lancer avant de rejouer demo-data-simple.sql. Sauvegardez avant.
DELETE FROM employee_teaching WHERE employee_id BETWEEN 1 AND 5;
DELETE FROM employee_guest_contract WHERE employee_id BETWEEN 1 AND 5;
DELETE FROM employee_assignment WHERE employee_id BETWEEN 1 AND 5;
DELETE FROM employee WHERE id BETWEEN 1 AND 5;
DELETE FROM diploma WHERE enrollment_id BETWEEN 1 AND 20;
DELETE FROM exam_session WHERE enrollment_id BETWEEN 1 AND 20;
DELETE FROM enrollment WHERE id BETWEEN 1 AND 20;
DELETE FROM beneficiary WHERE id BETWEEN 1 AND 20;
DELETE FROM center_association_partner WHERE center_association_id IN (SELECT id FROM center_association WHERE center_id IN (SELECT id FROM center WHERE code IN ('CAS-01','CAS-02','CAS-03','MOH-01','RAB-01')));
DELETE FROM center_association WHERE center_id IN (SELECT id FROM center WHERE code IN ('CAS-01','CAS-02','CAS-03','MOH-01','RAB-01'));
DELETE FROM association WHERE name_ar IN ('جمعية الأمل للتنمية','جمعية النور للتنمية');
DELETE FROM center_filiere WHERE center_id IN (SELECT id FROM center WHERE code IN ('CAS-01','CAS-02','CAS-03','MOH-01','RAB-01'));
DELETE FROM center_space WHERE center_id IN (SELECT id FROM center WHERE code IN ('CAS-01','CAS-02','CAS-03','MOH-01','RAB-01'));
DELETE FROM center_floor_area WHERE center_id IN (SELECT id FROM center WHERE code IN ('CAS-01','CAS-02','CAS-03','MOH-01','RAB-01'));
DELETE FROM center WHERE code IN ('CAS-01','CAS-02','CAS-03','MOH-01','RAB-01');
