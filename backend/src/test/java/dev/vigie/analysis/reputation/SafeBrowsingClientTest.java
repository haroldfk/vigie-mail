package dev.vigie.analysis.reputation;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.queryParam;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.hamcrest.Matchers.startsWith;

class SafeBrowsingClientTest {

    private MockRestServiceServer server;
    private SafeBrowsingClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        client = new SafeBrowsingClient(builder, new ReputationProperties.SafeBrowsing("https://sb.test", "cle-google"));
    }

    @Test
    void phishingIsMalicious() {
        server.expect(requestTo(startsWith("https://sb.test/v5/urls:search")))
                .andExpect(method(HttpMethod.GET))
                .andExpect(queryParam("key", "cle-google"))
                .andExpect(queryParam("alt", "json"))    // sinon Google répond en Protocol Buffers
                .andRespond(withSuccess("""
                        {"threats":[{"url":"https://paypa1.com/login","threatTypes":["SOCIAL_ENGINEERING"]}],"cacheDuration":"300s"}
                        """, MediaType.APPLICATION_JSON));

        ReputationResult result = client.check("https://paypa1.com/login");

        assertThat(result.verdict()).isEqualTo(ReputationVerdict.MALICIOUS);
        assertThat(result.reason()).get().satisfies(r -> {
            assertThat(r.code()).isEqualTo("SAFE_BROWSING_LISTED");
            assertThat(r.message()).contains("hameçonnage");
        });
    }

    @Test
    void emptyResponseIsNotListed() {
        server.expect(requestTo(startsWith("https://sb.test/v5/urls:search")))
                .andRespond(withSuccess("{\"cacheDuration\":\"300s\"}", MediaType.APPLICATION_JSON));

        assertThat(client.check("https://example.com/").verdict()).isEqualTo(ReputationVerdict.NOT_LISTED);
    }

    @Test
    void linkWithItsOwnParametersIsFullyEncoded() {
        server.expect(requestTo("https://sb.test/v5/urls:search"
                        + "?urls=https%3A%2F%2Fexample.com%2F%3Fa%3D1%26b%3D%7Bx%7D%2B2&alt=json&key=cle-google"))
                .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

        assertThat(client.check("https://example.com/?a=1&b={x}+2").verdict()).isEqualTo(ReputationVerdict.NOT_LISTED);
    }

    @Test
    void malwareMessage() {
        assertThat(SafeBrowsingClient.reasonFor(java.util.Set.of("MALWARE")).message())
                .contains("logiciels malveillants");
    }
}
