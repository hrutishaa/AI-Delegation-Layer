package dev.hrutishaa.delegation.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.file.Path;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@SpringBootTest
@AutoConfigureMockMvc
class DelegationApiTest {

    private static final Path AUDIT = Path.of(System.getProperty("java.io.tmpdir"), "delegation-audit-" + UUID.randomUUID());

    @DynamicPropertySource
    static void auditDirectory(DynamicPropertyRegistry registry) {
        registry.add("delegation.audit.directory", AUDIT::toString);
    }

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper mapper;

    @Test
    void exposesPlaybooksToolsAndHealth() throws Exception {
        mvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.playbooks").value("/api/playbooks"));
        mvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
        mvc.perform(get("/api/playbooks"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andExpect(jsonPath("$[?(@.id == 'research')]").exists());
        mvc.perform(get("/api/tools"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(7));
    }

    @Test
    void runsResearchCodingAndSupport() throws Exception {
        JsonNode research = postRun("""
                {"playbookId":"research","input":{"question":"How does a playbook stop a run?"}}
                """);
        assertThat(research.get("status").asText()).isEqualTo("COMPLETED");
        assertThat(research.get("reason").asText()).contains("brief.composed");
        assertThat(research.at("/output/steps/compose/brief").asText()).contains("stop");
        assertThat(research.get("audit").get(0).get("kind").asText()).isEqualTo("PLAYBOOK_LOADED");
        assertThat(research.get("audit").get(research.get("audit").size() - 1).get("kind").asText()).isEqualTo("STOP");
        assertThat(AUDIT.resolve(research.get("runId").asText() + ".json")).exists();

        mvc.perform(get("/api/runs/" + research.get("runId").asText()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.playbookId").value("research"));

        JsonNode coding = postRun("""
                {"playbookId":"coding","input":{"task":"logging in a Spring service"}}
                """);
        assertThat(coding.get("status").asText()).isEqualTo("COMPLETED");
        assertThat(coding.at("/output/steps/review/findings/0/notes").toString()).contains("logger");

        JsonNode billing = postRun("""
                {"playbookId":"support-triage","input":{"ticket":"I was charged twice on my last invoice and need a refund"}}
                """);
        assertThat(billing.get("status").asText()).isEqualTo("COMPLETED");
        assertThat(billing.at("/output/steps/draft/reply").asText()).contains("billing");
        assertThat(billing.at("/output/steps/draft/reply").asText()).contains("medium");
    }

    @Test
    void rejectsAMissingPlaybookAndMissingInput() throws Exception {
        mvc.perform(post("/api/runs")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"playbookId\":\"missing\",\"input\":{}}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("playbook_not_found"));

        mvc.perform(post("/api/runs")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"playbookId\":\"research\",\"input\":{}}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("invalid_input"))
                .andExpect(jsonPath("$.details[0]").value("question"));

        mvc.perform(get("/api/runs/run-does-not-exist"))
                .andExpect(status().isNotFound());
    }

    private JsonNode postRun(String json) throws Exception {
        MvcResult response = mvc.perform(post("/api/runs")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json))
                .andExpect(status().isOk())
                .andReturn();
        return mapper.readTree(response.getResponse().getContentAsString());
    }
}
