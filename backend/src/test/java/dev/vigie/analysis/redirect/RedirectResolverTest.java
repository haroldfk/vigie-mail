package dev.vigie.analysis.redirect;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;

/** Un vrai petit serveur HTTP local joue les sites qui redirigent. */
class RedirectResolverTest {

    private HttpServer server;
    private String base;
    private final AtomicReference<String> lastMethod = new AtomicReference<>();

    @BeforeEach
    void start() throws IOException {
        server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        base = "http://127.0.0.1:" + server.getAddress().getPort();
        redirect("/court", "/etape1");
        redirect("/etape1", base + "/etape2");
        redirect("/etape2", "/arrivee");
        server.createContext("/arrivee", ex -> {
            lastMethod.set(ex.getRequestMethod());
            ex.sendResponseHeaders(200, -1);
            ex.close();
        });
        server.createContext("/boucle", ex -> {
            ex.getResponseHeaders().add("Location", "/boucle");
            ex.sendResponseHeaders(302, -1);
            ex.close();
        });
        server.createContext("/sans-head", ex -> {
            if ("HEAD".equals(ex.getRequestMethod())) {
                ex.sendResponseHeaders(405, -1);
            } else {
                ex.getResponseHeaders().add("Location", "/arrivee");
                ex.sendResponseHeaders(301, -1);
            }
            ex.close();
        });
        server.createContext("/lent", ex -> {
            try {
                Thread.sleep(3_000);
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
            ex.sendResponseHeaders(200, -1);
            ex.close();
        });
        server.start();
    }

    private void redirect(String path, String location) {
        server.createContext(path, ex -> {
            ex.getResponseHeaders().add("Location", location);
            ex.sendResponseHeaders(301, -1);
            ex.close();
        });
    }

    @AfterEach
    void stop() {
        server.stop(0);
    }

    /** Pour les tests seulement : on autorise 127.0.0.1, interdit en production. */
    private RedirectResolver resolver(AddressPolicy policy) {
        return new RedirectResolver(new RedirectProperties(true, 5, Duration.ofMillis(1500)), policy);
    }

    private RedirectResolver allowingLocalhost() {
        return resolver(a -> true);
    }

    @Test
    void followsChainToFinalDestinationWithHead() {
        RedirectChain chain = allowingLocalhost().resolve(base + "/court");

        assertThat(chain.complete()).isTrue();
        assertThat(chain.hops()).isEqualTo(3);
        assertThat(chain.finalUrl()).isEqualTo(base + "/arrivee");
        assertThat(lastMethod.get()).isEqualTo("HEAD");
    }

    @Test
    void fallsBackToGetWhenHeadIsRefused() {
        RedirectChain chain = allowingLocalhost().resolve(base + "/sans-head");

        assertThat(chain.complete()).isTrue();
        assertThat(chain.finalUrl()).isEqualTo(base + "/arrivee");
    }

    @Test
    void stopsAfterMaxHops() {
        RedirectChain chain = allowingLocalhost().resolve(base + "/boucle");

        assertThat(chain.complete()).isFalse();
        assertThat(chain.hops()).isEqualTo(6);
    }

    @Test
    void slowSiteIsCutByTimeout() {
        long start = System.nanoTime();
        RedirectChain chain = allowingLocalhost().resolve(base + "/lent");

        assertThat(Duration.ofNanos(System.nanoTime() - start)).isLessThan(Duration.ofMillis(2_500));
        assertThat(chain.complete()).isFalse();
    }

    @Test
    void productionPolicyRefusesInternalAddresses() {
        RedirectChain chain = resolver(AddressPolicy.publicOnly()).resolve(base + "/court");

        assertThat(chain.blocked()).isTrue();
        assertThat(chain.hops()).isZero();
    }

    /** « .invalid » n'existe jamais (RFC 2606) : site éteint ou panne DNS, pas une attaque SSRF. */
    @Test
    void unknownHostIsNotReportedAsInternal() {
        RedirectChain chain = resolver(AddressPolicy.publicOnly()).resolve("https://site-disparu.invalid/");

        assertThat(chain.blocked()).isFalse();
        assertThat(chain.complete()).isFalse();
    }

    /** Java ne sait pas lire un nom avec « _ » : le lien n'est pas suivi, mais pas accusé non plus. */
    @Test
    void unreadableHostIsNotReportedAsInternal() {
        RedirectChain chain = resolver(AddressPolicy.publicOnly()).resolve("https://ma_boutique.example.com/");

        assertThat(chain.blocked()).isFalse();
        assertThat(chain.complete()).isFalse();
    }

    @Test
    void publicOnlyPolicy() throws Exception {
        AddressPolicy policy = AddressPolicy.publicOnly();
        for (String internal : new String[]{"127.0.0.1", "10.1.2.3", "172.16.0.1", "192.168.1.1",
                "169.254.169.254", "100.64.0.1", "0.0.0.0", "::1", "fd00::1", "fe80::1"}) {
            assertThat(policy.allowed(InetAddress.getByName(internal))).as(internal).isFalse();
        }
        assertThat(policy.allowed(InetAddress.getByName("93.184.215.14"))).isTrue();
        assertThat(policy.allowed(InetAddress.getByName("2606:4700::1111"))).isTrue();
    }

    @Test
    void disabledDoesNothing() {
        RedirectChain chain = RedirectResolver.disabled().resolve(base + "/court");

        assertThat(chain.hops()).isZero();
        assertThat(chain.complete()).isFalse();
    }
}
