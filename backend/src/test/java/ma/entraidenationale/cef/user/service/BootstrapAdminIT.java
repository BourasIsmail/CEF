package ma.entraidenationale.cef.user.service;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.TestPropertySource;

import ma.entraidenationale.cef.AbstractMysqlIT;

/** Le compte initial n'est créé qu'à partir des variables d'environnement, une seule fois, sans mot de passe en clair. */
@TestPropertySource(properties = {
        "cef.security.bootstrap-admin-email=boot.admin@cef.test",
        "cef.security.bootstrap-admin-password=Hq6%Tz3&Yn8@Cr"})
class BootstrapAdminIT extends AbstractMysqlIT {

    @Autowired
    private JdbcTemplate jdbc;

    @AfterAll
    static void cleanUp(@Autowired JdbcTemplate jdbc) {
        jdbc.update("DELETE FROM app_user WHERE email = 'boot.admin@cef.test'");
    }

    @Test
    void createsTheFirstAdminOnlyWhenNoUserExists() {
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM app_user WHERE email = 'boot.admin@cef.test' AND role = 'ADMIN' AND enabled", Long.class))
                .isEqualTo(1L);
        String hash = jdbc.queryForObject("SELECT password_hash FROM app_user WHERE email = 'boot.admin@cef.test'", String.class);
        assertThat(hash).startsWith("{bcrypt}").doesNotContain("Hq6%Tz3&Yn8@Cr");
        assertThat(jdbc.queryForObject("SELECT must_change_password FROM app_user WHERE email = 'boot.admin@cef.test'", Boolean.class)).isTrue();
    }
}
