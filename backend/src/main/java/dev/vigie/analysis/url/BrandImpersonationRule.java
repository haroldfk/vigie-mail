package dev.vigie.analysis.url;

import dev.vigie.domain.Reason;
import dev.vigie.domain.Severity;

import java.util.Optional;

/**
 * Détecte un nom de marque dans un domaine qui n'appartient pas à la marque
 * (« paypal-securite.com », « amaz0n.fr », « paypa1.com »).
 */
final class BrandImpersonationRule implements UrlRule {

    private final BrandCatalog brands;

    BrandImpersonationRule(BrandCatalog brands) {
        this.brands = brands;
    }

    @Override
    public Optional<Reason> check(ParsedUrl url) {
        String host = url.asciiHost();
        String[] tokens = normalizeLookalikes(host).split("[.-]");
        String joined = String.join("", tokens);
        for (String brand : brands.brands()) {
            if (mentions(tokens, joined, brand) && !brands.isOfficial(brand, url.registrableDomain(), host)) {
                return Optional.of(new Reason("BRAND_IMPERSONATION", Severity.DANGER, 45,
                        "Le lien utilise le nom « " + brand + " » mais ne mène pas à un site officiel de la marque ("
                                + url.registrableDomain() + ")."));
            }
        }
        return Optional.empty();
    }

    /**
     * Un label qui commence par la marque (« paypal-securite », « amazonfr »), ou, pour les noms longs,
     * qui la contient. Les noms courts comme « apple » ne sont cherchés qu'en début de label, pour ne pas
     * signaler « pineapple.com ».
     */
    static boolean mentions(String[] tokens, String joined, String brand) {
        for (String token : tokens) {
            if (token.startsWith(brand) || (brand.length() >= 7 && token.contains(brand))) {
                return true;
            }
        }
        return brand.length() >= 7 && joined.contains(brand);
    }

    /** Remplace les chiffres souvent utilisés à la place de lettres : 0→o, 1→l, 3→e, 5→s, 4→a. */
    static String normalizeLookalikes(String s) {
        return s.replace('0', 'o').replace('1', 'l').replace('3', 'e').replace('5', 's').replace('4', 'a')
                .replace("rn", "m").replace("vv", "w");
    }
}
