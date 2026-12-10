package dev.vigie.analysis.redirect;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(RedirectProperties.class)
public class RedirectConfig {

    @Bean
    RedirectResolver redirectResolver(RedirectProperties props) {
        return new RedirectResolver(props, AddressPolicy.publicOnly());
    }
}
