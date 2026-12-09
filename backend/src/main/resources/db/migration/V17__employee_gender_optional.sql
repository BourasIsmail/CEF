-- Le sexe n'est pas fourni par SUIVI RH : il devient facultatif (le CHECK accepte NULL).
ALTER TABLE employee MODIFY gender CHAR(1) NULL;
