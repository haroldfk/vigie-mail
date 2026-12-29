package dev.vigie.analysis.url;

import java.net.IDN;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;

/**
 * Un lien découpé en morceaux utiles aux règles.
 *
 * @param original   le lien tel que reçu
 * @param scheme     http ou https, en minuscules
 * @param host       l'hôte tel qu'écrit (peut contenir des caractères non ASCII)
 * @param asciiHost  l'hôte converti en ASCII (punycode « xn-- » si besoin)
 * @param userInfo   la partie avant « @ » dans l'autorité, ou null
 * @param path       le chemin, ou une chaîne vide
 */
public record ParsedUrl(String original, String scheme, String host, String asciiHost, String userInfo,
                        String path) {

    public static ParsedUrl parse(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new InvalidUrlException("Le lien est vide.");
        }
        String trimmed = raw.strip();
        URI uri;
        try {
            uri = new URI(trimmed);
        } catch (URISyntaxException e) {
            throw new InvalidUrlException("Le lien n'est pas valide : " + e.getReason() + ".");
        }
        String scheme = uri.getScheme() == null ? null : uri.getScheme().toLowerCase(Locale.ROOT);
        if (!"http".equals(scheme) && !"https".equals(scheme)) {
            throw new InvalidUrlException("Seuls les liens http et https sont analysés.");
        }
        // getHost() renvoie null pour les hôtes non ASCII : on lit l'autorité nous-mêmes.
        String authority = uri.getRawAuthority();
        if (authority == null || authority.isBlank()) {
            throw new InvalidUrlException("Le lien n'a pas de nom de domaine.");
        }
        String userInfo = null;
        int at = authority.lastIndexOf('@');
        if (at >= 0) {
            userInfo = authority.substring(0, at);
            authority = authority.substring(at + 1);
        }
        String host = stripPort(authority).toLowerCase(Locale.ROOT);
        if (host.endsWith(".")) {
            host = host.substring(0, host.length() - 1);
        }
        if (host.isEmpty()) {
            throw new InvalidUrlException("Le lien n'a pas de nom de domaine.");
        }
        String asciiHost;
        try {
            asciiHost = host.startsWith("[") ? host : IDN.toASCII(host, IDN.ALLOW_UNASSIGNED);
        } catch (IllegalArgumentException e) {
            throw new InvalidUrlException("Le nom de domaine n'est pas valide.");
        }
        String path = uri.getRawPath() == null ? "" : uri.getRawPath();
        return new ParsedUrl(trimmed, scheme, host, asciiHost.toLowerCase(Locale.ROOT), userInfo, path);
    }

    private static String stripPort(String authority) {
        if (authority.startsWith("[")) {
            int end = authority.indexOf(']');
            return end > 0 ? authority.substring(0, end + 1) : authority;
        }
        int colon = authority.lastIndexOf(':');
        return colon >= 0 ? authority.substring(0, colon) : authority;
    }

    /** L'hôte tel qu'il s'affiche : « xn--pypal-4ve.com » redevient « pаypal.com ». */
    public String unicodeHost() {
        return IDN.toUnicode(asciiHost, IDN.ALLOW_UNASSIGNED);
    }

    /** Le domaine enregistré, approximé par les deux derniers labels (ex. « paypal.com »). */
    public String registrableDomain() {
        String[] labels = asciiHost.split("\\.");
        if (labels.length <= 2) {
            return asciiHost;
        }
        return labels[labels.length - 2] + "." + labels[labels.length - 1];
    }
}
