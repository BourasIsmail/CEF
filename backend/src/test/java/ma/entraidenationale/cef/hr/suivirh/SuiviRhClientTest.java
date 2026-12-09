package ma.entraidenationale.cef.hr.suivirh;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.sun.net.httpserver.HttpServer;

import ma.entraidenationale.cef.common.ServiceUnavailableException;

/** Le client est testé contre un faux serveur qui reproduit le format du guide de l'API interne SUIVI RH. */
class SuiviRhClientTest {

    private static final String PROVINCES = """
            [{"id":83,"symbols":"SC","name_trans":{"ar":"المقر المركزي","fr":"Siège central"},"coordination_id":13,
              "coordination":{"id":13,"name_trans":{"ar":"جهة","fr":"Région"}}}]""";
    private static final String PERSONS = """
            [{"id":1234567,"matricule":"A12345","nom_prenom_ar":"فلان","nom_prenom_fr":"NOM PRENOM",
              "grade":{"id":12,"name_trans":{"ar":"متصرف","fr":"Administrateur"},"echelle":10}},
             {"id":2,"matricule":"B1","nom_prenom_ar":null,"nom_prenom_fr":"SANS GRADE","grade":null}]""";

    private HttpServer server;
    private final AtomicInteger calls = new AtomicInteger();
    private volatile String lastSecretHeader;
    private volatile String lastSignature;
    private volatile String lastTimestamp;
    private volatile String lastPath;
    private volatile int status = 200;
    private volatile boolean cloudflare = false;

    @BeforeEach
    void start() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", ex -> {
            calls.incrementAndGet();
            lastSecretHeader = ex.getRequestHeaders().getFirst("X-Internal-Secret");
            lastSignature = ex.getRequestHeaders().getFirst("X-Internal-Signature");
            lastTimestamp = ex.getRequestHeaders().getFirst("X-Internal-Timestamp");
            lastPath = ex.getRequestURI().getRawPath();
            byte[] body = (lastPath.endsWith("/provinces") ? PROVINCES : PERSONS).getBytes(StandardCharsets.UTF_8);
            ex.getResponseHeaders().add("Content-Type", "application/json");
            if (cloudflare) {
                ex.getResponseHeaders().add("cf-mitigated", "challenge");
            }
            ex.sendResponseHeaders(status, status == 200 ? body.length : -1);
            if (status == 200) {
                ex.getResponseBody().write(body);
            }
            ex.close();
        });
        server.start();
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    private SuiviRhClient client(String auth, String token, String secret) {
        return new SuiviRhClient(new SuiviRhProperties("http://127.0.0.1:" + server.getAddress().getPort(), auth, token, secret,
                Duration.ofMinutes(5), Duration.ofSeconds(5)));
    }

    @Test
    void tokenAuthenticationReadsProvincesAndPersons() {
        SuiviRhClient c = client("token", "s3cret", null);
        var provinces = c.provinces();
        assertThat(provinces).hasSize(1);
        assertThat(provinces.get(0).nameFr()).isEqualTo("Siège central");
        assertThat(provinces.get(0).coordinationNameFr()).isEqualTo("Région");
        assertThat(lastSecretHeader).isEqualTo("s3cret");

        var persons = c.persons(83);
        assertThat(lastPath).isEqualTo("/api/internal/v1/personnes/province/83");
        assertThat(persons).hasSize(2);
        assertThat(persons.get(0).matricule()).isEqualTo("A12345");
        assertThat(persons.get(0).gradeAr()).isEqualTo("متصرف");
        assertThat(persons.get(0).echelle()).isEqualTo(10);
        assertThat(persons.get(1).gradeAr()).isNull();
        assertThat(persons.get(1).echelle()).isNull();
        assertThat(persons.get(1).nameAr()).isNull();
    }

    @Test
    void hmacSignatureCoversMethodUriTimestampAndEmptyBody() {
        SuiviRhClient c = client("hmac", null, "topsecret");
        c.persons(83);
        assertThat(lastSecretHeader).isNull();
        assertThat(lastSignature).isEqualTo(SuiviRhClient.sign("topsecret", "GET|/api/internal/v1/personnes/province/83|" + lastTimestamp + "|"));
        assertThat(lastSignature).matches("[0-9a-f]{64}");
    }

    @Test
    void responsesAreCached() {
        SuiviRhClient c = client("token", "s3cret", null);
        c.persons(83);
        c.persons(83);
        assertThat(calls.get()).isEqualTo(1);
    }

    @Test
    void remoteErrorsAreReportedAsUnavailable() {
        status = 403;
        assertThatThrownBy(() -> client("token", "x", null).provinces())
                .isInstanceOf(ServiceUnavailableException.class).hasMessageContaining("403");
    }

    @Test
    void cloudflareChallengeIsRecognised() {
        status = 403;
        cloudflare = true;
        assertThatThrownBy(() -> client("token", "x", null).provinces())
                .isInstanceOf(ServiceUnavailableException.class)
                .satisfies(e -> assertThat(((ServiceUnavailableException) e).getCode()).isEqualTo("suivirh.cloudflare_challenge"));
    }

    @Test
    void notConfiguredIsReported() {
        SuiviRhClient c = new SuiviRhClient(new SuiviRhProperties("", "token", "", "", null, null));
        assertThat(c.configured()).isFalse();
        assertThatThrownBy(c::provinces).isInstanceOf(ServiceUnavailableException.class);
    }
}
