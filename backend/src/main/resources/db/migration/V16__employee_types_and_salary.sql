-- Nouvelles صفات du personnel : عون, متطوع, منسق تربوي
ALTER TABLE employee DROP CHECK ck_employee_type;
ALTER TABLE employee ADD CONSTRAINT ck_employee_type CHECK (employee_type IN
    ('PEDAGOGICAL', 'CENTER_DIRECTOR', 'ADMINISTRATIVE', 'GUEST_TRAINER', 'AUXILIARY', 'VOLUNTEER', 'PEDAGOGICAL_COORDINATOR'));
