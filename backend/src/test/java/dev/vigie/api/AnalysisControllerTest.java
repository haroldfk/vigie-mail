package dev.vigie.api;

import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Pas d'appel réseau pendant les tests : RDAP et redirections coupés, URLhaus et Safe Browsing sans clé.
@SpringBootTest(properties = {"vigie.reputation.rdap.enabled=false", "vigie.redirects.enabled=false"})
@AutoConfigureMockMvc
class AnalysisControllerTest {

    @Autowired
    private MockMvc mvc;

    @Test
    void healthIsPublic() throws Exception {
        mvc.perform(get("/actuator/health")).andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    void analyzeThenReadBack() throws Exception {
        String body = mvc.perform(post("/api/v1/analyses/url")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"url\":\"https://paypa1.com/login\"}"))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.verdict").value("DANGEROUS"))
                .andExpect(jsonPath("$.status").value("PARTIAL"))
                .andExpect(jsonPath("$.reasons[0].code").value("BRAND_IMPERSONATION"))
                .andReturn().getResponse().getContentAsString();

        String id = JsonPath.read(body, "$.id");
        mvc.perform(get("/api/v1/analyses/" + id)).andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(id));
    }

    @Test
    void unknownAnalysisIs404() throws Exception {
        mvc.perform(get("/api/v1/analyses/" + UUID.randomUUID())).andExpect(status().isNotFound());
    }

    @Test
    void invalidUrlIs400WithMessage() throws Exception {
        mvc.perform(post("/api/v1/analyses/url")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"url\":\"ftp://example.com\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.detail").value("Seuls les liens http et https sont analysés."));
    }

    @Test
    void missingUrlIs400() throws Exception {
        mvc.perform(post("/api/v1/analyses/url").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void otherPathsAreClosed() throws Exception {
        mvc.perform(get("/actuator/env")).andExpect(status().isForbidden());
    }

    @Test
    void analyzeEmailFile() throws Exception {
        byte[] eml = Files.readAllBytes(Path.of("../samples/emails/03-phishing-paypal-compte-limite.eml"));
        mvc.perform(post("/api/v1/analyses/email")
                        .contentType("message/rfc822")
                        .content(eml))
                .andExpect(status().isAccepted())
                .andExpect(jsonPath("$.verdict").value("DANGEROUS"))
                .andExpect(jsonPath("$.id").exists());
    }

    @Test
    void emptyEmailIs400() throws Exception {
        mvc.perform(post("/api/v1/analyses/email")
                        .contentType("message/rfc822")
                        .content(new byte[0]))
                .andExpect(status().isBadRequest());
    }
}
