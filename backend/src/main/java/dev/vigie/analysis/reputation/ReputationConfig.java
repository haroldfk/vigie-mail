package dev.vigie.analysis.reputation;

import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

import java.time.Clock;
import java.util.List;

@Configuration
@EnableConfigurationProperties(ReputationProperties.class)
public class ReputationConfig {

    @Bean
    UrlhausClient urlhausClient(ReputationProperties props) {
        return new UrlhausClient(restClient(props), props.urlhaus());
    }

    @Bean
    SafeBrowsingClient safeBrowsingClient(ReputationProperties props) {
        return new SafeBrowsingClient(restClient(props), props.safeBrowsing());
    }

    @Bean
    RdapClient rdapClient(ReputationProperties props) {
        return new RdapClient(restClient(props), props.rdap(), Clock.systemUTC());
    }

    /** En arrière-plan : une panne de l'IANA ne doit pas bloquer le démarrage. */
    @Bean
    ApplicationRunner rdapPreload(RdapClient rdap) {
        return args -> {
            if (rdap.enabled()) {
                Thread.startVirtualThread(rdap::preload);
            }
        };
    }

    @Bean
    ReputationService reputationService(List<ReputationProvider> providers, ReputationProperties props) {
        return new ReputationService(providers, props.timeout(), props.cacheTtl(), Clock.systemUTC());
    }

    private static RestClient.Builder restClient(ReputationProperties props) {
        var factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(props.timeout());
        factory.setReadTimeout(props.timeout());
        return RestClient.builder().requestFactory(factory);
    }
}
