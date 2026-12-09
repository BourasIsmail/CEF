package ma.entraidenationale.cef.hr.suivirh;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import ma.entraidenationale.cef.common.ServiceUnavailableException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Client lecture seule de l'API interne SUIVI RH, avec petit cache en mémoire (limite : 120 requêtes/minute). */
@Component
public class SuiviRhClient {

    private static final Logger log = LoggerFactory.getLogger(SuiviRhClient.class);
    private static final String API = "/api/internal/v1";

    /** Personne telle que renvoyée par SUIVI RH (sans l'indicateur d'import). */
    public record RemotePerson(long ppr, String matricule, String nameAr, String nameFr, String gradeAr, String gradeFr, Integer echelle) {
    }

    private record Cached(Instant at, JsonNode body) {
    }

    private final SuiviRhProperties props;
    private final JsonMapper json = JsonMapper.builder().build();
    private final HttpClient http = HttpClient.newBuilder().version(HttpClient.Version.HTTP_1_1).connectTimeout(Duration.ofSeconds(5)).build();
    private final ConcurrentHashMap<String, Cached> cache = new ConcurrentHashMap<>();

    public SuiviRhClient(SuiviRhProperties props) {
        this.props = props;
    }

    public boolean configured() {
        return props.configured();
    }

    public List<SuiviRhDtos.Province> provinces() {
        List<SuiviRhDtos.Province> out = new ArrayList<>();
        for (JsonNode n : get(API + "/provinces")) {
            JsonNode name = n.path("name_trans");
            JsonNode coord = n.path("coordination").path("name_trans");
            out.add(new SuiviRhDtos.Province(n.path("id").asLong(), text(n, "symbols"), text(name, "ar"), text(name, "fr"),
                    text(coord, "ar"), text(coord, "fr")));
        }
        return out;
    }

    public List<RemotePerson> persons(long provinceId) {
        List<RemotePerson> out = new ArrayList<>();
        for (JsonNode n : get(API + "/personnes/province/" + provinceId)) {
            JsonNode grade = n.path("grade");
            JsonNode gradeName = grade.path("name_trans");
            out.add(new RemotePerson(n.path("id").asLong(), text(n, "matricule"), text(n, "nom_prenom_ar"), text(n, "nom_prenom_fr"),
                    text(gradeName, "ar"), text(gradeName, "fr"), grade.path("echelle").isNumber() ? grade.path("echelle").asInt() : null));
        }
        return out;
    }

    // ------------------------------------------------------------------ HTTP

    private JsonNode get(String uri) {
        if (!props.configured()) {
            throw new ServiceUnavailableException("suivirh.not_configured", "L'accès à SUIVI RH n'est pas configuré");
        }
        Duration ttl = props.cacheTtl() == null ? Duration.ofMinutes(5) : props.cacheTtl();
        Cached hit = cache.get(uri);
        if (hit != null && hit.at().plus(ttl).isAfter(Instant.now())) {
            return hit.body();
        }
        try {
            String base = props.baseUrl().replaceAll("/+$", "");
            HttpRequest.Builder rb = HttpRequest.newBuilder(URI.create(base + uri))
                    .timeout(props.timeout() == null ? Duration.ofSeconds(20) : props.timeout())
                    .header("Accept", "application/json").GET();
            if ("hmac".equalsIgnoreCase(props.auth())) {
                String ts = String.valueOf(Instant.now().getEpochSecond());
                rb.header("X-Internal-Timestamp", ts).header("X-Internal-Signature", sign(props.secret(), "GET|" + uri + "|" + ts + "|"));
            } else {
                rb.header("X-Internal-Secret", props.token());
            }
            HttpResponse<String> res = http.send(rb.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (res.statusCode() != 200) {
                log.warn("SUIVI RH {} -> HTTP {}", uri, res.statusCode());
                if (res.headers().firstValue("cf-mitigated").isPresent()) {
                    throw new ServiceUnavailableException("suivirh.cloudflare_challenge",
                            "SUIVI RH est protégé par Cloudflare, qui bloque l'adresse IP de ce serveur");
                }
                throw new ServiceUnavailableException("suivirh.http_" + res.statusCode(),
                        "SUIVI RH a répondu avec le statut " + res.statusCode());
            }
            JsonNode body = json.readTree(res.body());
            if (!body.isArray()) {
                throw new ServiceUnavailableException("suivirh.bad_response", "Réponse inattendue de SUIVI RH");
            }
            cache.put(uri, new Cached(Instant.now(), body));
            return body;
        } catch (IOException e) {
            log.warn("SUIVI RH {} injoignable : {}", uri, e.toString());
            throw new ServiceUnavailableException("suivirh.unreachable", "SUIVI RH est injoignable");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new ServiceUnavailableException("suivirh.unreachable", "SUIVI RH est injoignable");
        }
    }

    /** hex( HMAC-SHA256( secret, payload ) ) en minuscules, comme l'exige le guide de l'API. */
    static String sign(String secret, String payload) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            return HexFormat.of().formatHex(mac.doFinal(payload.getBytes(StandardCharsets.UTF_8)));
        } catch (java.security.GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String text(JsonNode n, String field) {
        JsonNode v = n.path(field);
        return v.isNull() || v.isMissingNode() ? null : v.asString();
    }
}
