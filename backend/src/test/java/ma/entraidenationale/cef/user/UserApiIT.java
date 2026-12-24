package ma.entraidenationale.cef.user;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

import ma.entraidenationale.cef.AbstractApiIT;
import ma.entraidenationale.cef.security.AppRole;
import ma.entraidenationale.cef.security.AppUserPrincipal;

/** Gestion des comptes : droits, profils et portées, protections (dernier admin, auto-désactivation), audit. */
class UserApiIT extends AbstractApiIT {

    @jakarta.persistence.PersistenceContext
    private jakarta.persistence.EntityManager em;

    private static final String PASSWORD = "Vx7#Kd2$Lm9!Bw";

        private static String email(String name) {
        return name.contains("@") ? name : name + "@cef.test";
    }

    private ResultActions create(String username, String role, String extra) throws Exception {
        return mvc.perform(post("/api/users").with(admin()).contentType(APPLICATION_JSON).content("""
                {"email": "%s", "fullName": "Utilisateur Test", "role": "%s"%s}
                """.formatted(email(username), role, extra.isEmpty() ? "" : ", " + extra)));
    }

    private long userId(String username) {
        return jdbc.queryForObject("SELECT id FROM app_user WHERE email = ?", Long.class, email(username));
    }

    /** Administrateur « réel » en base (id connu) pour tester les protections liées à soi-même. */
    private org.springframework.test.web.servlet.request.RequestPostProcessor realAdmin(String username) throws Exception {
        create(username, "ADMIN", "").andExpect(status().isCreated());
        return org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors
                .user(new AppUserPrincipal(userId(username), email(username), AppRole.ADMIN, null, null, null));
    }

    // ------------------------------------------------------------------ droits

    @Test
    void onlyAdminsManageAccounts() throws Exception {
        mvc.perform(get("/api/users")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/users").with(regional("06"))).andExpect(status().isForbidden());
        mvc.perform(get("/api/users").with(provincial("0601"))).andExpect(status().isForbidden());
        mvc.perform(get("/api/users").with(admin())).andExpect(status().isOk());
        mvc.perform(post("/api/users").with(provincial("0601")).contentType(APPLICATION_JSON)
                .content("{\"email\": \"x.y@cef.test\", \"fullName\": \"X\", \"role\": \"ADMIN\"}"))
                .andExpect(status().isForbidden());
    }

    // ------------------------------------------------------------------ création

    @Test
    void scopeFollowsTheProfile() throws Exception {
        create("admin.two", "ADMIN", "\"regionId\": " + regionId("06"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.regionId").doesNotExist()).andExpect(jsonPath("$.provinceId").doesNotExist());
        create("reg.six", "REGIONAL", "\"regionId\": " + regionId("06"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.regionNameAr").exists()).andExpect(jsonPath("$.enabled").value(true))
                .andExpect(jsonPath("$.preferredLocale").value("ar"));
        // la région d'un provincial est déduite de sa province, quoi qu'on envoie
        create("prov.cas", "PROVINCIAL", "\"provinceId\": " + provinceId("0601") + ", \"regionId\": " + regionId("04"))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.regionId").value(regionId("06")))
                .andExpect(jsonPath("$.provinceNameAr").exists());
    }

    @Test
    void creationRules() throws Exception {
        create("reg.six", "REGIONAL", "").andExpect(status().isUnprocessableContent()).andExpect(jsonPath("$.code").value("user.region_required"));
        create("prov.x", "PROVINCIAL", "").andExpect(status().isUnprocessableContent()).andExpect(jsonPath("$.code").value("user.province_required"));
        create("prov.x", "PROVINCIAL", "\"provinceId\": 999999").andExpect(status().isUnprocessableContent());
        create("mgr.x", "CENTER_MANAGER", "").andExpect(status().isUnprocessableContent()).andExpect(jsonPath("$.code").value("user.role_not_available"));
        create("a b", "ADMIN", "").andExpect(status().isBadRequest()).andExpect(jsonPath("$.errors.email").exists());
        create("ok.user", "ADMIN", "").andExpect(status().isCreated());
        create("OK.USER", "ADMIN", "").andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("user.email_exists"));
    }

    @Test
    void newAccountsGetTheDefaultPasswordAndMustChangeIt() throws Exception {
        create("ok.user", "ADMIN", "").andExpect(status().isCreated()).andExpect(jsonPath("$.passwordChangeRequired").value(true));
        mvc.perform(post("/api/auth/login").contentType(APPLICATION_JSON).content("{\"email\": \"ok.user@cef.test\", \"password\": \"%s\"}".formatted(PASSWORD)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.passwordChangeRequired").value(true));
        assertThat(jdbc.queryForObject("SELECT must_change_password FROM app_user WHERE email = 'ok.user@cef.test'", Boolean.class)).isTrue();
    }

    // ------------------------------------------------------------------ liste

    @Test
    void listFiltersAndHidesSecrets() throws Exception {
        create("reg.six", "REGIONAL", "\"regionId\": " + regionId("06")).andExpect(status().isCreated());
        create("prov.cas", "PROVINCIAL", "\"provinceId\": " + provinceId("0601")).andExpect(status().isCreated());
        mvc.perform(get("/api/users").with(admin())).andExpect(jsonPath("$.content", hasSize(2)))
                .andExpect(jsonPath("$.content[0].passwordHash").doesNotExist());
        mvc.perform(get("/api/users").with(admin()).param("role", "REGIONAL")).andExpect(jsonPath("$.totalElements").value(1));
        mvc.perform(get("/api/users").with(admin()).param("search", "PROV")).andExpect(jsonPath("$.totalElements").value(1));
        mvc.perform(get("/api/users").with(admin()).param("enabled", "false")).andExpect(jsonPath("$.totalElements").value(0));
        mvc.perform(get("/api/users").with(admin()).param("sort", "inexistant")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/users/" + userId("reg.six")).with(admin())).andExpect(jsonPath("$.email").value("reg.six@cef.test"));
        mvc.perform(get("/api/users/999999").with(admin())).andExpect(status().isNotFound());
    }

    // ------------------------------------------------------------------ modification, désactivation

    @Test
    void changingProfileOrScopeRevokesSessions() throws Exception {
        create("prov.cas", "PROVINCIAL", "\"provinceId\": " + provinceId("0601")).andExpect(status().isCreated());
        long id = userId("prov.cas");
        mvc.perform(post("/api/auth/login").contentType(APPLICATION_JSON).content("{\"email\": \"prov.cas@cef.test\", \"password\": \"%s\"}".formatted(PASSWORD)))
                .andExpect(status().isOk());
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM refresh_token WHERE user_id = ? AND revoked_at IS NULL", Long.class, id)).isEqualTo(1L);

        mvc.perform(put("/api/users/" + id).with(admin()).contentType(APPLICATION_JSON).content("""
                {"email": "prov.cas@cef.test", "fullName": "Nouveau Nom", "role": "PROVINCIAL", "provinceId": %d}""".formatted(provinceId("0602"))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.provinceId").value(provinceId("0602")));
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM refresh_token WHERE user_id = ? AND revoked_at IS NULL", Long.class, id)).isZero();
    }

    @Test
    void renamingAloneKeepsSessions() throws Exception {
        create("prov.cas", "PROVINCIAL", "\"provinceId\": " + provinceId("0601")).andExpect(status().isCreated());
        long id = userId("prov.cas");
        mvc.perform(post("/api/auth/login").contentType(APPLICATION_JSON).content("{\"email\": \"prov.cas@cef.test\", \"password\": \"%s\"}".formatted(PASSWORD)));
        mvc.perform(put("/api/users/" + id).with(admin()).contentType(APPLICATION_JSON).content("""
                {"email": "prov.cas@cef.test", "fullName": "Autre Nom", "role": "PROVINCIAL", "provinceId": %d}""".formatted(provinceId("0601")))).andExpect(status().isOk());
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM refresh_token WHERE user_id = ? AND revoked_at IS NULL", Long.class, id)).isEqualTo(1L);
    }

    @Test
    void emailIsTheLoginAndCanBeChangedCaseInsensitively() throws Exception {
        create("prov.cas", "PROVINCIAL", "\"provinceId\": " + provinceId("0601")).andExpect(status().isCreated());
        create("other", "ADMIN", "").andExpect(status().isCreated());
        long id = userId("prov.cas");
        // connexion insensible à la casse et aux espaces
        mvc.perform(post("/api/auth/login").contentType(APPLICATION_JSON).content("{\"email\": \"  PROV.Cas@CEF.test \", \"password\": \"%s\"}".formatted(PASSWORD)))
                .andExpect(status().isOk());
        // l'e-mail d'un autre compte est refusé, un nouvel e-mail devient l'identifiant
        mvc.perform(put("/api/users/" + id).with(admin()).contentType(APPLICATION_JSON).content("""
                {"email": "OTHER@cef.test", "fullName": "X", "role": "PROVINCIAL", "provinceId": %d}""".formatted(provinceId("0601"))))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("user.email_exists"));
        mvc.perform(put("/api/users/" + id).with(admin()).contentType(APPLICATION_JSON).content("""
                {"email": "Nouveau.Mail@cef.test", "fullName": "X", "role": "PROVINCIAL", "provinceId": %d}""".formatted(provinceId("0601"))))
                .andExpect(status().isOk()).andExpect(jsonPath("$.email").value("nouveau.mail@cef.test"));
        mvc.perform(post("/api/auth/login").contentType(APPLICATION_JSON).content("{\"email\": \"nouveau.mail@cef.test\", \"password\": \"%s\"}".formatted(PASSWORD)))
                .andExpect(status().isOk());
        mvc.perform(post("/api/auth/login").contentType(APPLICATION_JSON).content("{\"email\": \"prov.cas@cef.test\", \"password\": \"%s\"}".formatted(PASSWORD)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void disablingBlocksLoginAndRevokesSessions() throws Exception {
        create("prov.cas", "PROVINCIAL", "\"provinceId\": " + provinceId("0601")).andExpect(status().isCreated());
        long id = userId("prov.cas");
        mvc.perform(post("/api/auth/login").contentType(APPLICATION_JSON).content("{\"email\": \"prov.cas@cef.test\", \"password\": \"%s\"}".formatted(PASSWORD)));
        mvc.perform(put("/api/users/" + id + "/enabled").with(admin()).contentType(APPLICATION_JSON).content("{\"enabled\": false}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.enabled").value(false));
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM refresh_token WHERE user_id = ? AND revoked_at IS NULL", Long.class, id)).isZero();
        mvc.perform(post("/api/auth/login").contentType(APPLICATION_JSON).content("{\"email\": \"prov.cas@cef.test\", \"password\": \"%s\"}".formatted(PASSWORD)))
                .andExpect(status().isUnauthorized());
        mvc.perform(put("/api/users/" + id + "/enabled").with(admin()).contentType(APPLICATION_JSON).content("{\"enabled\": true}"))
                .andExpect(jsonPath("$.enabled").value(true));
        mvc.perform(post("/api/auth/login").contentType(APPLICATION_JSON).content("{\"email\": \"prov.cas@cef.test\", \"password\": \"%s\"}".formatted(PASSWORD)))
                .andExpect(status().isOk());
    }

    @Test
    void reenablingClearsALock() throws Exception {
        create("prov.cas", "PROVINCIAL", "\"provinceId\": " + provinceId("0601")).andExpect(status().isCreated());
        for (int i = 0; i < 5; i++) {
            mvc.perform(post("/api/auth/login").contentType(APPLICATION_JSON).content("{\"email\": \"prov.cas@cef.test\", \"password\": \"Mauvais-mdp-123\"}"));
        }
        mvc.perform(get("/api/users/" + userId("prov.cas")).with(admin())).andExpect(jsonPath("$.locked").value(true));
        mvc.perform(put("/api/users/" + userId("prov.cas") + "/enabled").with(admin()).contentType(APPLICATION_JSON).content("{\"enabled\": true}"))
                .andExpect(jsonPath("$.locked").value(false));
    }

    @Test
    void safeguardsAgainstLockingEveryoneOut() throws Exception {
        var me = realAdmin("boss.one");
        long meId = userId("boss.one");
        // acteur distinct de boss.one même si l'auto-incrément a donné l'id 1 à ce dernier
        var root = org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user(
                new ma.entraidenationale.cef.security.AppUserPrincipal(999_999L, "root", ma.entraidenationale.cef.security.AppRole.ADMIN, null, null, null));
        // pas d'auto-désactivation, pas de changement de son propre profil
        mvc.perform(put("/api/users/" + meId + "/enabled").with(me).contentType(APPLICATION_JSON).content("{\"enabled\": false}"))
                .andExpect(status().isUnprocessableContent()).andExpect(jsonPath("$.code").value("user.self_disable"));
        mvc.perform(put("/api/users/" + meId).with(me).contentType(APPLICATION_JSON)
                .content("{\"email\": \"boss.one@cef.test\", \"fullName\": \"Boss\", \"role\": \"REGIONAL\", \"regionId\": %d}".formatted(regionId("06"))))
                .andExpect(status().isUnprocessableContent()).andExpect(jsonPath("$.code").value("user.self_role"));

        // le dernier administrateur actif ne peut être ni désactivé ni rétrogradé (par un autre compte)
        create("boss.two", "ADMIN", "").andExpect(status().isCreated());
        long otherAdmin = userId("boss.two");
        mvc.perform(put("/api/users/" + otherAdmin + "/enabled").with(me).contentType(APPLICATION_JSON).content("{\"enabled\": false}"))
                .andExpect(status().isOk());                                    // boss.one reste actif
        mvc.perform(put("/api/users/" + meId + "/enabled").with(root).contentType(APPLICATION_JSON).content("{\"enabled\": false}"))
                .andExpect(status().isUnprocessableContent()).andExpect(jsonPath("$.code").value("user.last_admin"));
        mvc.perform(put("/api/users/" + meId).with(root).contentType(APPLICATION_JSON)
                .content("{\"email\": \"boss.one@cef.test\", \"fullName\": \"Boss\", \"role\": \"REGIONAL\", \"regionId\": %d}".formatted(regionId("06"))))
                .andExpect(status().isUnprocessableContent()).andExpect(jsonPath("$.code").value("user.last_admin"));
    }

    @Test
    void adminResetsAPasswordToTheDefaultAndSessionsAreCut() throws Exception {
        create("prov.cas", "PROVINCIAL", "\"provinceId\": " + provinceId("0601")).andExpect(status().isCreated());
        long id = userId("prov.cas");
        // l'utilisateur a déjà choisi son propre mot de passe
        jdbc.update("UPDATE app_user SET password_hash = ?, must_change_password = FALSE WHERE id = ?", "{noop}autre", id);
        em.clear();
        mvc.perform(post("/api/auth/login").contentType(APPLICATION_JSON).content("{\"email\": \"prov.cas@cef.test\", \"password\": \"autre\"}"))
                .andExpect(status().isOk());
        mvc.perform(put("/api/users/" + id + "/password").with(admin())).andExpect(status().isNoContent());
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM refresh_token WHERE user_id = ? AND revoked_at IS NULL", Long.class, id)).isZero();
        mvc.perform(post("/api/auth/login").contentType(APPLICATION_JSON).content("{\"email\": \"prov.cas@cef.test\", \"password\": \"autre\"}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/auth/login").contentType(APPLICATION_JSON).content("{\"email\": \"prov.cas@cef.test\", \"password\": \"%s\"}".formatted(PASSWORD)))
                .andExpect(status().isOk()).andExpect(jsonPath("$.passwordChangeRequired").value(true));
    }

    @Test
    void anAdminCannotResetHisOwnPassword() throws Exception {
        var me = realAdmin("boss.two");
        mvc.perform(put("/api/users/" + userId("boss.two") + "/password").with(me))
                .andExpect(status().isUnprocessableContent()).andExpect(jsonPath("$.code").value("user.self_reset"));
    }

    // ------------------------------------------------------------------ audit

    @Test
    void accountChangesAreAuditedWithoutSecrets() throws Exception {
        create("prov.cas", "PROVINCIAL", "\"provinceId\": " + provinceId("0601")).andExpect(status().isCreated());
        long id = userId("prov.cas");
        mvc.perform(put("/api/users/" + id + "/enabled").with(admin()).contentType(APPLICATION_JSON).content("{\"enabled\": false}"));
        mvc.perform(put("/api/users/" + id + "/password").with(admin()));
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM audit_log WHERE entity_type = 'APP_USER' AND entity_id = ?", Long.class, id)).isEqualTo(3L);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM audit_log WHERE entity_type = 'APP_USER' AND (changes LIKE '%bcrypt%' OR changes LIKE '%Vx7#%')", Long.class)).isZero();
    }
}
