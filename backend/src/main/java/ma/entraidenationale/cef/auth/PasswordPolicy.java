package ma.entraidenationale.cef.auth;

import ma.entraidenationale.cef.common.BusinessRuleException;

/** Règle de mot de passe : 8 à 64 caractères, sans autre contrainte de composition. */
public final class PasswordPolicy {

    public static final int MIN_LENGTH = 8;
    public static final int MAX_LENGTH = 64; // bcrypt ignore / refuse au-delà de 72 octets

    private PasswordPolicy() {
    }

    public static void check(String password, String email) {
        if (password == null || password.length() < MIN_LENGTH || password.length() > MAX_LENGTH) {
            throw new BusinessRuleException("password.weak",
                    "Le mot de passe doit comporter entre " + MIN_LENGTH + " et " + MAX_LENGTH + " caractères");
        }
    }
}
