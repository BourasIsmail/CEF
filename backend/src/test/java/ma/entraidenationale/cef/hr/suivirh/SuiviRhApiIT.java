package ma.entraidenationale.cef.hr.suivirh;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.when;
import static org.springframework.http.MediaType.APPLICATION_JSON;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import ma.entraidenationale.cef.AbstractApiIT;
import ma.entraidenationale.cef.common.ServiceUnavailableException;
import ma.entraidenationale.cef.hr.suivirh.SuiviRhClient.RemotePerson;

class SuiviRhApiIT extends AbstractApiIT {

    @MockitoBean
    SuiviRhClient client;

    @BeforeEach
    void remote() {
        when(client.configured()).thenReturn(true);
        when(client.persons(anyLong())).thenReturn(List.of(
                new RemotePerson(11, "EN-9001", "أحمد العلوي", "AHMED ALAOUI", "متصرف", "Administrateur", 10),
                new RemotePerson(12, "EN-9002", "سعاد بنعلي", "SOUAD BENALI", null, "Technicien", null)));
    }

    private String body(long center, String type, String persons) {
        return """
                {"centerId": %d, "employeeType": "%s", "suiviRhProvinceId": 83, "persons": %s}""".formatted(center, type, persons);
    }

    @Test
    void listsPersonsAndFlagsTheOnesAlreadyImported() throws Exception {
        jdbc.update("UPDATE employee SET rank_number = 'EN-9001' WHERE id = (SELECT id FROM (SELECT MIN(id) AS id FROM employee WHERE administrative_status = 'ENTRAIDE_NATIONALE') x)");
        mvc.perform(get("/api/suivi-rh/persons").param("provinceId", "83").with(provincial("0601")))
                .andExpect(status().isOk()).andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[0].matricule").value("EN-9001")).andExpect(jsonPath("$[0].alreadyImported").value(true))
                .andExpect(jsonPath("$[1].alreadyImported").value(false));
    }

    @Test
    void importCreatesOneEntraideAgentPerPersonInTheCenter() throws Exception {
        long center = centerId("CAS-01");
        mvc.perform(post("/api/suivi-rh/import").with(provincial("0601")).contentType(APPLICATION_JSON)
                        .content(body(center, "AUXILIARY", "[{\"ppr\": 11, \"gender\": \"M\"}, {\"ppr\": 12, \"gender\": \"F\"}]")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.created").value(2)).andExpect(jsonPath("$.skipped", hasSize(0)));
        var row = jdbc.queryForMap("SELECT * FROM employee WHERE rank_number = 'EN-9001'");
        assertThat(row.get("full_name_ar")).isEqualTo("أحمد العلوي");
        assertThat(row.get("full_name_fr")).isEqualTo("AHMED ALAOUI");
        assertThat(row.get("employee_type")).isEqualTo("AUXILIARY");
        assertThat(row.get("administrative_status")).isEqualTo("ENTRAIDE_NATIONALE");
        assertThat(row.get("en_grade")).isEqualTo("متصرف");
        assertThat(row.get("en_scale")).isEqualTo("10");
        assertThat(row.get("center_id")).isEqualTo(center);
        // grade arabe absent : repli sur le grade français ; aucune échelle
        var second = jdbc.queryForMap("SELECT * FROM employee WHERE rank_number = 'EN-9002'");
        assertThat(second.get("en_grade")).isEqualTo("Technicien");
        assertThat(second.get("en_scale")).isNull();
        assertThat(second.get("gender")).isEqualTo("F");

        // rejouer l'import : tout est ignoré, rien n'est dupliqué
        mvc.perform(post("/api/suivi-rh/import").with(provincial("0601")).contentType(APPLICATION_JSON)
                        .content(body(center, "AUXILIARY", "[{\"ppr\": 11, \"gender\": \"M\"}]")))
                .andExpect(jsonPath("$.created").value(0)).andExpect(jsonPath("$.skipped[0]").value("EN-9001"));
    }

    @Test
    void unknownPersonsAreSkippedAndGenderIsRequired() throws Exception {
        long center = centerId("CAS-01");
        mvc.perform(post("/api/suivi-rh/import").with(admin()).contentType(APPLICATION_JSON)
                        .content(body(center, "VOLUNTEER", "[{\"ppr\": 999, \"gender\": \"M\"}]")))
                .andExpect(jsonPath("$.created").value(0)).andExpect(jsonPath("$.skipped[0]").value("999"));
        mvc.perform(post("/api/suivi-rh/import").with(admin()).contentType(APPLICATION_JSON)
                        .content(body(center, "VOLUNTEER", "[{\"ppr\": 11}]")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void provincialCannotAttachToACenterOfAnotherProvince() throws Exception {
        mvc.perform(post("/api/suivi-rh/import").with(provincial("0602")).contentType(APPLICATION_JSON)
                        .content(body(centerId("CAS-01"), "AUXILIARY", "[{\"ppr\": 11, \"gender\": \"M\"}]")))
                .andExpect(status().isNotFound());
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM employee WHERE rank_number = 'EN-9001'", Long.class)).isZero();
    }

    @Test
    void onlyAdminsAndProvincialsCanUseIt() throws Exception {
        mvc.perform(get("/api/suivi-rh/provinces").with(regional("06"))).andExpect(status().isForbidden());
        mvc.perform(get("/api/suivi-rh/provinces")).andExpect(status().isUnauthorized());
    }

    @Test
    void unavailableServiceIsReportedAs503() throws Exception {
        when(client.persons(anyLong())).thenThrow(new ServiceUnavailableException("suivirh.unreachable", "SUIVI RH est injoignable"));
        mvc.perform(get("/api/suivi-rh/persons").param("provinceId", "83").with(admin()))
                .andExpect(status().isServiceUnavailable()).andExpect(jsonPath("$.code").value("suivirh.unreachable"));
    }
}
