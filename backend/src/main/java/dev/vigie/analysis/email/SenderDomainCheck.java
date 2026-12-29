package dev.vigie.analysis.email;

import dev.vigie.analysis.url.BrandCatalog;
import dev.vigie.analysis.url.InvalidUrlException;
import dev.vigie.analysis.url.ParsedUrl;
import dev.vigie.analysis.url.UrlRules;
import dev.vigie.domain.Reason;
import dev.vigie.domain.Severity;

import java.util.Optional;

/** Contrôles sur le domaine de l'adresse de l'expéditeur. */
final class SenderDomainCheck {

    private final BrandCatalog brands;

    SenderDomainCheck(BrandCatalog brands) {
        this.brands = brands;
    }

    /** Réutilise la règle d'imitation de marque des liens sur le domaine de l'expéditeur. */
    Optional<Reason> impersonation(String domain) {
        try {
            ParsedUrl asUrl = ParsedUrl.parse("https://" + domain + "/");
            return UrlRules.all(brands).stream()
                    .map(rule -> rule.check(asUrl))
                    .flatMap(Optional::stream)
                    .filter(r -> r.code().equals("BRAND_IMPERSONATION") || r.code().equals("NON_ASCII_DOMAIN"))
                    .findFirst()
                    .map(r -> new Reason("SENDER_DOMAIN_IMPERSONATION", Severity.DANGER, 45,
                            "L'adresse de l'expéditeur (" + domain + ") imite un domaine officiel. " + r.message()));
        } catch (InvalidUrlException e) {
            return Optional.empty();
        }
    }

    /**
     * Deux domaines différents mais qui se ressemblent : l'un contient le nom de l'autre
     * (societe-exemple-fr.com / societe-exemple.fr) ou ils ne diffèrent que de 1 ou 2 lettres.
     */
    static boolean looksLike(String senderDomain, String recipientDomain) {
        String s = core(senderDomain);
        String r = core(recipientDomain);
        if (r.length() < 5 || s.equals(r) && senderDomain.equals(recipientDomain)) {
            return false;
        }
        if (senderDomain.equals(recipientDomain) || senderDomain.endsWith("." + recipientDomain)) {
            return false;
        }
        return s.contains(r) || r.contains(s) && s.length() >= 5 || levenshtein(s, r) <= 2;
    }

    /** « mail.societe-exemple.fr » → « societeexemple » : le nom sans sous-domaine, extension ni tiret. */
    static String core(String domain) {
        String[] labels = domain.toLowerCase().split("\\.");
        String name = labels.length >= 2 ? labels[labels.length - 2] : labels[0];
        return name.replace("-", "");
    }

    static int levenshtein(String a, String b) {
        int[] prev = new int[b.length() + 1];
        int[] cur = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) {
            prev[j] = j;
        }
        for (int i = 1; i <= a.length(); i++) {
            cur[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                cur[j] = Math.min(Math.min(cur[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost);
            }
            int[] tmp = prev;
            prev = cur;
            cur = tmp;
        }
        return prev[b.length()];
    }
}
