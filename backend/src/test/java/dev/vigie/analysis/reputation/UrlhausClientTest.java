package dev.vigie.analysis.reputation;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class UrlhausClientTest {

    private MockRestServiceServer server;
    private UrlhausClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        client = new UrlhausClient(builder, new ReputationProperties.Urlhaus("https://urlhaus.test", "cle-test"));
    }

    @Test
    void listedUrlIsMalicious() {
        server.expect(requestTo("https://urlhaus.test/v1/url/"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Auth-Key", "cle-test"))
                .andExpect(content().formDataContains(java.util.Map.of("url", "http://198.51.100.7/x.exe")))
                .andRespond(withSuccess("""
                        {"query_status":"ok","url_status":"online","threat":"malware_download","tags":["elf"]}
                        """, MediaType.APPLICATION_JSON));

        ReputationResult result = client.check("http://198.51.100.7/x.exe");

        assertThat(result.verdict()).isEqualTo(ReputationVerdict.MALICIOUS);
        assertThat(result.reason()).get().satisfies(r -> {
            assertThat(r.code()).isEqualTo("URLHAUS_LISTED");
            assertThat(r.message()).contains("encore actif");
        });
    }

    @Test
    void unknownUrlIsNotListed() {
        server.expect(requestTo("https://urlhaus.test/v1/url/"))
                .andRespond(withSuccess("{\"query_status\":\"no_results\"}", MediaType.APPLICATION_JSON));

        assertThat(client.check("https://example.com/").verdict()).isEqualTo(ReputationVerdict.NOT_LISTED);
    }

    @Test
    void unexpectedStatusIsUnknown() {
        server.expect(requestTo("https://urlhaus.test/v1/url/"))
                .andRespond(withSuccess("{\"query_status\":\"invalid_url\"}", MediaType.APPLICATION_JSON));

        assertThat(client.check("https://example.com/").verdict()).isEqualTo(ReputationVerdict.UNKNOWN);
    }

    @Test
    void serverErrorIsThrown() {
        server.expect(requestTo("https://urlhaus.test/v1/url/")).andRespond(withServerError());

        assertThatThrownBy(() -> client.check("https://example.com/")).isInstanceOf(RuntimeException.class);
    }

    @Test
    void disabledWithoutKey() {
        var noKey = new UrlhausClient(RestClient.builder(), new ReputationProperties.Urlhaus(null, " "));
        assertThat(noKey.enabled()).isFalse();
    }
}
