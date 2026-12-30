package dev.vigie.analysis.reputation;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.ExpectedCount;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class RdapClientTest {

    private static final Instant NOW = Instant.parse("2026-12-10T12:00:00Z");
    private static final String BOOTSTRAP = """
            {"version":"1.0","services":[
              [["com","net"],["https://rdap.verisign.test/com/v1/"]],
              [["fr"],["http://rdap.nic.test/","https://rdap.nic.test/"]]
            ]}
            """;

    private MockRestServiceServer server;
    private RdapClient client;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        client = new RdapClient(builder, new ReputationProperties.Rdap(true, "https://iana.test/dns.json"),
                Clock.fixed(NOW, ZoneOffset.UTC));
    }

    private void bootstrap() {
        server.expect(ExpectedCount.once(), requestTo("https://iana.test/dns.json"))
                .andRespond(withSuccess(BOOTSTRAP, MediaType.APPLICATION_JSON));
    }

    private static String registeredOn(String date) {
        return """
                {"objectClassName":"domain","ldhName":"x","events":[
                  {"eventAction":"last changed","eventDate":"2026-12-09T00:00:00Z"},
                  {"eventAction":"registration","eventDate":"%s"}]}
                """.formatted(date);
    }

    @Test
    void domainCreatedThreeDaysAgoIsSuspicious() {
        bootstrap();
        server.expect(requestTo("https://rdap.verisign.test/com/v1/domain/paypa1-securite.com"))
                .andRespond(withSuccess(registeredOn("2026-12-07T09:00:00Z"), MediaType.APPLICATION_JSON));

        ReputationResult r = client.check("https://login.paypa1-securite.com/verif");

        assertThat(r.verdict()).isEqualTo(ReputationVerdict.SUSPICIOUS);
        assertThat(r.reason()).get().satisfies(reason -> {
            assertThat(reason.code()).isEqualTo("DOMAIN_VERY_RECENT");
            assertThat(reason.message()).contains("il y a 3 jours");
        });
    }

    @Test
    void oldDomainIsNotListedAndHttpsServerIsPreferred() {
        bootstrap();
        server.expect(requestTo("https://rdap.nic.test/domain/laposte.fr"))
                .andRespond(withSuccess(registeredOn("1998-05-12T00:00:00Z"), MediaType.APPLICATION_JSON));

        assertThat(client.check("https://www.laposte.fr/suivi").verdict()).isEqualTo(ReputationVerdict.NOT_LISTED);
    }

    @Test
    void bootstrapAndDomainAreCached() {
        bootstrap();
        server.expect(ExpectedCount.once(), requestTo("https://rdap.verisign.test/com/v1/domain/example.com"))
                .andRespond(withSuccess(registeredOn("1995-08-14T04:00:00Z"), MediaType.APPLICATION_JSON));

        client.check("https://example.com/a");
        client.check("https://www.example.com/b");

        server.verify();
    }

    @Test
    void domainMissingFromRegistryIsUnknownAndAskedAgain() {
        bootstrap();
        server.expect(ExpectedCount.twice(), requestTo("https://rdap.verisign.test/com/v1/domain/inconnu.com"))
                .andRespond(withStatus(HttpStatus.NOT_FOUND));

        assertThat(client.check("https://inconnu.com/").verdict()).isEqualTo(ReputationVerdict.UNKNOWN);
        assertThat(client.check("https://inconnu.com/").verdict()).isEqualTo(ReputationVerdict.UNKNOWN);
        server.verify();
    }

    @Test
    void tldWithoutRdapServerDoesNotMakeTheCheckPartial() {
        bootstrap();

        assertThat(client.check("https://exemple.zz/").verdict()).isEqualTo(ReputationVerdict.NOT_LISTED);
    }

    @Test
    void preloadedBootstrapIsReused() {
        bootstrap();
        server.expect(requestTo("https://rdap.verisign.test/com/v1/domain/example.com"))
                .andRespond(withSuccess(registeredOn("1995-08-14T04:00:00Z"), MediaType.APPLICATION_JSON));

        client.preload();

        assertThat(client.check("https://example.com/").verdict()).isEqualTo(ReputationVerdict.NOT_LISTED);
        server.verify();
    }

    @Test
    void ipAddressHasNoRegistrationDate() {
        assertThat(client.check("http://203.0.113.42/login").verdict()).isEqualTo(ReputationVerdict.NOT_LISTED);
    }

    @Test
    void thresholds() {
        assertThat(RdapClient.reasonFor(Duration.ofHours(5))).get()
                .satisfies(r -> assertThat(r.message()).contains("aujourd'hui"));
        assertThat(RdapClient.reasonFor(Duration.ofDays(12))).get()
                .satisfies(r -> assertThat(r.code()).isEqualTo("DOMAIN_RECENT"));
        assertThat(RdapClient.reasonFor(Duration.ofDays(45))).isEmpty();
    }
}
