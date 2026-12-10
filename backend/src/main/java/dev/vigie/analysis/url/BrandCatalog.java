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

    /**
     * Noms sous lesquels une marque se présente dans le nom d'expéditeur d'un e-mail
     * (« Assurance Maladie » pour ameli...). Comparés sans espaces, accents ni majuscules.
     */
    private static final Map<String, List<String>> DISPLAY_ALIASES = Map.of(
            "ameli", List.of("assurancemaladie", "ameli", "cpam"),
            "impots", List.of("impots", "financespubliques", "dgfip", "impotsgouv"),
            "laposte", List.of("laposte"),
            "colissimo", List.of("colissimo"),
            "chronopost", List.of("chronopost"),
            "antai", List.of("antai", "amende"),
            "paypal", List.of("paypal"),
            "microsoft", List.of("microsoft", "office365", "outlook"),
            "netflix", List.of("netflix"),
            "amazon", List.of("amazon"));

    /** La marque citée dans un nom d'expéditeur, s'il y en a une. */
    public java.util.Optional<String> brandInDisplayName(String displayName) {
        String n = java.text.Normalizer.normalize(displayName, java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9]", "");
        return DISPLAY_ALIASES.entrySet().stream()
                .filter(e -> e.getValue().stream().anyMatch(n::contains))
                .map(Map.Entry::getKey)
                .sorted()
                .findFirst();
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
