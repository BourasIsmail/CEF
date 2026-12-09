package ma.entraidenationale.cef.hr.suivirh;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Accès à l'API interne de SUIVI RH (lecture seule). {@code auth} vaut « token » (en-tête X-Internal-Secret) ou
 * « hmac » (signature SHA-256). Les identifiants viennent uniquement de variables d'environnement.
 */
@ConfigurationProperties(prefix = "cef.suivirh")
public record SuiviRhProperties(String baseUrl, String auth, String token, String secret, Duration cacheTtl, Duration timeout) {

    public boolean configured() {
        if (baseUrl == null || baseUrl.isBlank()) {
            return false;
        }
        return "hmac".equalsIgnoreCase(auth) ? notBlank(secret) : notBlank(token);
    }

    private static boolean notBlank(String v) {
        return v != null && !v.isBlank();
    }
}
