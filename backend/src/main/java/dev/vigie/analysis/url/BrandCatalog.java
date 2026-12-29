package dev.vigie.analysis.url;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Marques souvent imitées et leurs domaines officiels. Une entrée sans point (« google ») est
 * une extension réservée à la marque, comme dans « blog.google ».
 * Liste de départ, à enrichir (fichier de configuration en semaine 3).
 */
public record BrandCatalog(Map<String, Set<String>> officialDomainsByBrand) {

    /**
     * Mots courants et autres marques, proches d'une marque du catalogue mais sans rapport avec elle.
     * Comparés au mot entier : « amelie » est écarté, « amelie123 » ne l'est pas.
     */
    private static final Map<String, Set<String>> UNRELATED_WORDS = Map.of(
            "amazon", Set.of("amazone", "amazones", "amazonas", "amazonia", "amazonie"),
            "ameli", Set.of("amelia", "amelie", "ameliorer", "amelioration"),
            "apple", Set.of("apples", "applebees", "applegate", "appleton"),
            "google", Set.of("goggle"),
            "impots", Set.of("impost", "impot", "imports"),
            "laposte", Set.of("lacoste"),
            "orange", Set.of("oranger", "orangeraie", "orangerie", "oranges", "orangeade", "orangetheory", "organe"),
            "paypal", Set.of("paypay"));

    public static BrandCatalog defaults() {
        return new BrandCatalog(Map.ofEntries(
                Map.entry("paypal", Set.of("paypal.com", "paypal.fr", "paypal.me", "paypalobjects.com")),
                Map.entry("amazon", Set.of("amazon", "amazon.com", "amazon.fr", "amazon.de", "amazon.co.uk",
                        "amazon.it", "amazon.es", "amazon.nl", "amazon.com.be", "amazon.ca", "amazonaws.com")),
                Map.entry("apple", Set.of("apple", "apple.com", "icloud.com")),
                Map.entry("microsoft", Set.of("microsoft", "microsoft.com", "live.com", "office.com", "outlook.com",
                        "microsoftonline.com", "microsoft365.com")),
                Map.entry("google", Set.of("google", "google.com", "google.fr", "google.de", "google.it", "google.es",
                        "google.be", "google.ch", "google.ca", "google.co.uk", "gmail.com", "googlemail.com",
                        "googleusercontent.com", "googleapis.com", "googletagmanager.com")),
                Map.entry("netflix", Set.of("netflix", "netflix.com")),
                Map.entry("ameli", Set.of("ameli.fr")),
                Map.entry("impots", Set.of("impots.gouv.fr")),
                Map.entry("laposte", Set.of("laposte.fr", "laposte.net")),
                Map.entry("colissimo", Set.of("colissimo.fr", "laposte.fr")),
                Map.entry("chronopost", Set.of("chronopost.fr")),
                Map.entry("antai", Set.of("antai.gouv.fr")),
                Map.entry("orange", Set.of("orange", "orange.fr", "orange.com", "orange.es", "orange.be", "orange.pl", "orange.cm")),
                Map.entry("societegenerale", Set.of("societegenerale.fr", "societegenerale.com")),
                Map.entry("creditagricole", Set.of("credit-agricole.fr", "credit-agricole.com")),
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

    boolean isUnrelatedWord(String brand, String word) {
        return UNRELATED_WORDS.getOrDefault(brand, Set.of()).contains(word);
    }

    public boolean isOfficial(String brand, String registrableDomain, String host) {
        Set<String> official = officialDomainsByBrand.getOrDefault(brand, Set.of());
        return official.contains(registrableDomain) || official.stream().anyMatch(d -> host.equals(d)
                || host.endsWith("." + d));
    }
}
