package dev.vigie.analysis.email;

import java.net.URI;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Extrait les liens d'un e-mail : liens écrits dans le texte, et liens HTML avec leur texte affiché. */
public final class LinkExtractor {

    /** Un lien HTML : l'adresse réelle (href) et le texte que voit le lecteur. */
    public record HtmlLink(String href, String text) {
    }

    private static final Pattern PLAIN_URL = Pattern.compile("https?://[^\\s<>\"')\\]]+", Pattern.CASE_INSENSITIVE);
    private static final Pattern ANCHOR = Pattern.compile(
            "<a\\b[^>]*?href\\s*=\\s*[\"']([^\"']+)[\"'][^>]*>(.*?)</a>", Pattern.CASE_INSENSITIVE | Pattern.DOTALL);
    private static final Pattern TAG = Pattern.compile("<[^>]+>");
    private static final Pattern DOMAIN_LIKE = Pattern.compile(
            "^(https?://)?(www\\.)?([a-z0-9-]+\\.)+[a-z]{2,}(/.*)?$", Pattern.CASE_INSENSITIVE);

    private LinkExtractor() {
    }

    public static List<HtmlLink> htmlLinks(String html) {
        List<HtmlLink> links = new ArrayList<>();
        if (html == null) {
            return links;
        }
        Matcher m = ANCHOR.matcher(html);
        while (m.find()) {
            String text = TAG.matcher(m.group(2)).replaceAll("").replace("&nbsp;", " ").strip();
            links.add(new HtmlLink(unescape(m.group(1).strip()), unescape(text)));
        }
        return links;
    }

    /** Tous les liens http(s) distincts, dans l'ordre d'apparition. */
    public static List<String> allUrls(String text, String html) {
        Set<String> urls = new LinkedHashSet<>();
        for (HtmlLink link : htmlLinks(html)) {
            if (link.href().toLowerCase(Locale.ROOT).startsWith("http")) {
                urls.add(link.href());
            }
        }
        for (String source : new String[]{text, html == null ? null : TAG.matcher(html).replaceAll(" ")}) {
            if (source == null) {
                continue;
            }
            Matcher m = PLAIN_URL.matcher(source);
            while (m.find()) {
                urls.add(stripTrailingPunctuation(m.group()));
            }
        }
        return List.copyOf(urls);
    }

    /**
     * Le texte affiché ressemble-t-il à une adresse de site différente de la vraie destination ?
     * Exemple : le lecteur voit « https://www.impots.gouv.fr/remboursement » mais le lien mène à 203.0.113.42.
     */
    public static boolean textShowsAnotherHost(HtmlLink link) {
        String shown = link.text().strip();
        if (!DOMAIN_LIKE.matcher(shown).matches()) {
            return false;
        }
        String shownHost = hostOf(shown.contains("://") ? shown : "http://" + shown);
        String realHost = hostOf(link.href());
        if (shownHost == null || realHost == null) {
            return false;
        }
        return !strip(realHost).equals(strip(shownHost)) && !realHost.endsWith("." + strip(shownHost));
    }

    private static String hostOf(String url) {
        try {
            String host = URI.create(url.strip()).getHost();
            return host == null ? null : host.toLowerCase(Locale.ROOT);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    private static String strip(String host) {
        return host.startsWith("www.") ? host.substring(4) : host;
    }

    private static String stripTrailingPunctuation(String url) {
        return url.replaceAll("[.,;:!?]+$", "");
    }

    private static String unescape(String s) {
        return s.replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&#39;", "'");
    }
}
