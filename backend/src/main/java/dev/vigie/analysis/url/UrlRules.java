package dev.vigie.analysis.url;

import dev.vigie.domain.Reason;
import dev.vigie.domain.Severity;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Règles rapides, sans appel externe. Les vérifications de réputation (URLhaus, Safe Browsing),
 * d'âge du domaine (RDAP) et de redirections arrivent en semaines 2 à 4.
 */
public final class UrlRules {

    private static final Pattern IPV4 = Pattern.compile("^\\d{1,3}(\\.\\d{1,3}){3}$");

    private static final Set<String> SHORTENERS = Set.of(
            "bit.ly", "tinyurl.com", "t.co", "goo.gl", "ow.ly", "is.gd", "buff.ly", "cutt.ly",
            "rebrand.ly", "shorturl.at", "tiny.cc", "rb.gy");

    private UrlRules() {
    }

    public static List<UrlRule> all(BrandCatalog brands) {
        return List.of(
                UrlRules::notEncrypted,
                UrlRules::ipAddressHost,
                UrlRules::credentialsInUrl,
                UrlRules::shortener,
                UrlRules::punycodeOrNonAscii,
                UrlRules::tooManySubdomains,
                new BrandImpersonationRule(brands));
    }

    static Optional<Reason> notEncrypted(ParsedUrl url) {
        if ("http".equals(url.scheme())) {
            return Optional.of(new Reason("NOT_HTTPS", Severity.WARNING, 10,
                    "Le lien n'est pas chiffré (http au lieu de https)."));
        }
        return Optional.empty();
    }

    static Optional<Reason> ipAddressHost(ParsedUrl url) {
        if (IPV4.matcher(url.asciiHost()).matches() || url.asciiHost().startsWith("[")) {
            return Optional.of(new Reason("IP_ADDRESS_HOST", Severity.DANGER, 35,
                    "Le lien pointe vers une adresse IP au lieu d'un nom de site."));
        }
        return Optional.empty();
    }

    static Optional<Reason> credentialsInUrl(ParsedUrl url) {
        if (url.userInfo() != null) {
            return Optional.of(new Reason("AT_SIGN_IN_HOST", Severity.DANGER, 40,
                    "Le lien contient « @ » : le vrai site est " + url.host()
                            + ", pas ce qui est écrit avant le @."));
        }
        return Optional.empty();
    }

    static Optional<Reason> shortener(ParsedUrl url) {
        if (SHORTENERS.contains(url.asciiHost())) {
            return Optional.of(new Reason("URL_SHORTENER", Severity.WARNING, 15,
                    "Lien raccourci : la vraie destination est cachée."));
        }
        return Optional.empty();
    }

    static Optional<Reason> punycodeOrNonAscii(ParsedUrl url) {
        boolean nonAscii = !url.host().equals(url.asciiHost()) || url.asciiHost().contains("xn--");
        if (nonAscii) {
            return Optional.of(new Reason("NON_ASCII_DOMAIN", Severity.DANGER, 35,
                    "Le nom du site contient des lettres d'autres alphabets, souvent utilisées pour imiter un vrai site ("
                            + url.asciiHost() + ")."));
        }
        return Optional.empty();
    }

    static Optional<Reason> tooManySubdomains(ParsedUrl url) {
        long dots = url.asciiHost().chars().filter(c -> c == '.').count();
        if (dots >= 4) {
            return Optional.of(new Reason("MANY_SUBDOMAINS", Severity.WARNING, 10,
                    "Le nom du site est anormalement long (" + url.asciiHost() + ")."));
        }
        return Optional.empty();
    }
}
