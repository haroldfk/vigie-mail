package dev.vigie.analysis.email;

import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Résultats SPF, DKIM et DMARC lus dans l'en-tête {@code Authentication-Results} (RFC 8601).
 *
 * <ul>
 *   <li><b>SPF</b> : le serveur qui a envoyé l'e-mail a-t-il le droit d'envoyer pour ce domaine ?</li>
 *   <li><b>DKIM</b> : la signature cryptographique de l'e-mail est-elle valide ?</li>
 *   <li><b>DMARC</b> : le domaine affiché dans « De : » correspond-il à un SPF ou DKIM valide ?
 *       C'est le test qui détecte l'usurpation pure (From: service@laposte.fr envoyé par un pirate).</li>
 * </ul>
 *
 * Ces en-têtes sont ajoutés par le serveur qui reçoit l'e-mail. Seul le plus haut (le dernier ajouté,
 * par notre propre serveur de réception) est lu : ceux du dessous ont pu être écrits par l'expéditeur.
 */
public record AuthResults(String spf, String dkim, String dmarc) {

    private static final Pattern RESULT = Pattern.compile("\\b(spf|dkim|dmarc)\\s*=\\s*([a-z]+)", Pattern.CASE_INSENSITIVE);

    public static AuthResults none() {
        return new AuthResults(null, null, null);
    }

    public static AuthResults parse(String header) {
        if (header == null || header.isBlank()) {
            return none();
        }
        String spf = null;
        String dkim = null;
        String dmarc = null;
        Matcher m = RESULT.matcher(header);
        while (m.find()) {
            String value = m.group(2).toLowerCase(Locale.ROOT);
            switch (m.group(1).toLowerCase(Locale.ROOT)) {
                case "spf" -> spf = spf == null ? value : spf;
                case "dkim" -> dkim = dkim == null || !"pass".equals(dkim) ? value : dkim;  // une signature valide suffit
                case "dmarc" -> dmarc = dmarc == null ? value : dmarc;
                default -> { }
            }
        }
        return new AuthResults(spf, dkim, dmarc);
    }

    public boolean present() {
        return spf != null || dkim != null || dmarc != null;
    }

    public Optional<String> spfResult() {
        return Optional.ofNullable(spf);
    }

    public Optional<String> dkimResult() {
        return Optional.ofNullable(dkim);
    }

    public Optional<String> dmarcResult() {
        return Optional.ofNullable(dmarc);
    }

    public boolean allPass() {
        return "pass".equals(spf) && "pass".equals(dkim) && "pass".equals(dmarc);
    }
}
