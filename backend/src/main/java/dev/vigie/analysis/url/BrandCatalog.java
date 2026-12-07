package dev.vigie.analysis.url;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Marques souvent imitées et leurs domaines officiels.
 * Liste de départ, à enrichir (fichier de configuration en semaine 3).
 */
public record BrandCatalog(Map<String, Set<String>> officialDomainsByBrand) {

    public static BrandCatalog defaults() {
        return new BrandCatalog(Map.ofEntries(
                Map.entry("paypal", Set.of("paypal.com", "paypal.fr", "paypal.me")),
                Map.entry("amazon", Set.of("amazon.com", "amazon.fr", "amazon.de", "amazon.co.uk")),
                Map.entry("apple", Set.of("apple.com", "icloud.com")),
                Map.entry("microsoft", Set.of("microsoft.com", "live.com", "office.com", "outlook.com")),
                Map.entry("google", Set.of("google.com", "google.fr", "gmail.com", "googleusercontent.com", "googleapis.com")),
                Map.entry("netflix", Set.of("netflix.com")),
                Map.entry("ameli", Set.of("ameli.fr")),
                Map.entry("impots", Set.of("impots.gouv.fr")),
                Map.entry("laposte", Set.of("laposte.fr", "laposte.net")),
                Map.entry("colissimo", Set.of("colissimo.fr", "laposte.fr")),
                Map.entry("chronopost", Set.of("chronopost.fr")),
                Map.entry("antai", Set.of("antai.gouv.fr")),
                Map.entry("orange", Set.of("orange.fr", "orange.com")),
                Map.entry("societegenerale", Set.of("societegenerale.fr", "societegenerale.com")),
                Map.entry("creditagricole", Set.of("credit-agricole.fr")),
                Map.entry("bnpparibas", Set.of("bnpparibas", "mabanque.bnpparibas", "bnpparibas.com"))));
    }

    public List<String> brands() {
        return officialDomainsByBrand.keySet().stream().sorted().toList();
    }

    public boolean isOfficial(String brand, String registrableDomain, String host) {
        Set<String> official = officialDomainsByBrand.getOrDefault(brand, Set.of());
        return official.contains(registrableDomain) || official.stream().anyMatch(d -> host.equals(d)
                || host.endsWith("." + d));
    }
}
