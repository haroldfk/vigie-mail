package dev.vigie.analysis.email;

import dev.vigie.analysis.url.BrandCatalog;
import dev.vigie.analysis.url.InvalidUrlException;
import dev.vigie.analysis.url.ParsedUrl;
import dev.vigie.analysis.url.UrlAnalyzer;
import dev.vigie.domain.Analysis;
import dev.vigie.domain.AnalysisStatus;
import dev.vigie.domain.Reason;
import dev.vigie.domain.Severity;
import dev.vigie.domain.Verdict;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Analyse d'un e-mail complet (.eml) :
 * <ol>
 *   <li>authentification de l'expéditeur (SPF, DKIM, DMARC) ;</li>
 *   <li>cohérence de l'expéditeur : nom affiché, domaine, adresse de réponse, domaine sosie ;</li>
 *   <li>liens : texte affiché trompeur, puis chaque lien passé à {@link UrlAnalyzer}.</li>
 * </ol>
 */
@Service
public class EmailAnalyzer {

    static final int MAX_LINKS = 10;

    /** Messageries grand public : un expéditeur « proche » de gmail.com n'imite pas le destinataire. */
    private static final Set<String> FREE_MAIL = Set.of("gmail.com", "outlook.com", "outlook.fr", "hotmail.com",
            "hotmail.fr", "yahoo.com", "yahoo.fr", "live.com", "live.fr", "orange.fr", "free.fr", "sfr.fr",
            "laposte.net", "icloud.com", "proton.me", "protonmail.com", "example.org");

    private static final Pattern EMAIL_IN_TEXT = Pattern.compile("[\\w.+-]+@([\\w-]+\\.)+[a-z]{2,}", Pattern.CASE_INSENSITIVE);

    private final UrlAnalyzer urlAnalyzer;
    private final BrandCatalog brands;
    private final SenderDomainCheck senderDomainCheck;

    public EmailAnalyzer(UrlAnalyzer urlAnalyzer) {
        this.urlAnalyzer = urlAnalyzer;
        this.brands = BrandCatalog.defaults();
        this.senderDomainCheck = new SenderDomainCheck(brands);
    }

    public Analysis analyze(byte[] raw) {
        ParsedEmail email = ParsedEmail.parse(raw);
        Map<String, Reason> reasons = new LinkedHashMap<>();

        authentication(email).forEach(r -> reasons.putIfAbsent(r.code(), r));
        sender(email).forEach(r -> reasons.putIfAbsent(r.code(), r));

        boolean complete = true;
        for (LinkExtractor.HtmlLink link : LinkExtractor.htmlLinks(email.htmlBody())) {
            if (LinkExtractor.textShowsAnotherHost(link)) {
                reasons.putIfAbsent("LINK_TEXT_MISMATCH", new Reason("LINK_TEXT_MISMATCH", Severity.DANGER, 40,
                        "Un lien affiche « " + shorten(link.text()) + " » mais mène ailleurs (" + hostOf(link.href()) + ")."));
            }
        }
        List<String> urls = LinkExtractor.allUrls(email.textBody(), email.htmlBody());
        for (String url : urls.subList(0, Math.min(urls.size(), MAX_LINKS))) {
            try {
                Analysis link = urlAnalyzer.analyze(url);
                complete &= link.status() == AnalysisStatus.COMPLETE;
                if (link.verdict() != Verdict.SAFE) {
                    String prefix = "Lien vers " + hostOf(url) + " : ";
                    link.reasons().stream()
                            .filter(r -> r.severity() != Severity.INFO)
                            .forEach(r -> reasons.putIfAbsent(r.code(),
                                    new Reason(r.code(), r.severity(), r.points(), prefix + lowerFirst(r.message()))));
                }
            } catch (InvalidUrlException ignored) {
                // lien mal formé dans l'e-mail : ignoré
            }
        }

        List<Reason> sorted = new ArrayList<>(reasons.values());
        sorted.sort(Comparator.comparing(Reason::severity).reversed().thenComparing(Reason::points, Comparator.reverseOrder()));
        return Analysis.of(sorted, complete ? AnalysisStatus.COMPLETE : AnalysisStatus.PARTIAL);
    }

    List<Reason> authentication(ParsedEmail email) {
        AuthResults auth = email.auth();
        String domain = email.fromDomain();
        List<Reason> out = new ArrayList<>();
        if (!auth.present()) {
            out.add(new Reason("AUTH_UNKNOWN", Severity.INFO, 0,
                    "Authentification de l'expéditeur impossible à vérifier : l'e-mail ne contient pas le résultat SPF/DKIM/DMARC."));
            return out;
        }
        if (auth.allPass()) {
            out.add(new Reason("AUTH_PASS", Severity.INFO, 0,
                    "Expéditeur authentifié : l'e-mail vient bien de " + domain + " (SPF, DKIM, DMARC)."));
            return out;
        }
        String dmarc = auth.dmarcResult().orElse("none");
        String spf = auth.spfResult().orElse("none");
        String dkim = auth.dkimResult().orElse("none");
        if (dmarc.equals("fail")) {
            out.add(new Reason("DMARC_FAIL", Severity.DANGER, 50,
                    "L'e-mail se présente comme venant de " + domain
                            + ", mais ce domaine ne l'a pas autorisé (DMARC en échec) : usurpation probable."));
        }
        if (spf.equals("fail") || spf.equals("softfail")) {
            out.add(new Reason("SPF_FAIL", Severity.WARNING, 20,
                    "Le serveur qui a envoyé l'e-mail n'est pas autorisé à écrire au nom de son domaine (SPF " + spf + ")."));
        }
        if (dkim.equals("fail")) {
            out.add(new Reason("DKIM_FAIL", Severity.WARNING, 15,
                    "La signature de l'e-mail est invalide : il a pu être modifié en route (DKIM en échec)."));
        }
        boolean nothingPassed = !spf.equals("pass") && !dkim.equals("pass") && !dmarc.equals("pass");
        if (out.isEmpty() && nothingPassed) {
            out.add(new Reason("NOT_AUTHENTICATED", Severity.WARNING, 10,
                    "L'expéditeur n'est pas authentifié (ni SPF, ni DKIM, ni DMARC valides)."));
        }
        return out;
    }

    List<Reason> sender(ParsedEmail email) {
        List<Reason> out = new ArrayList<>();
        String fromDomain = email.fromDomain();
        Optional<String> fromRegistrable = registrable(fromDomain);

        // 1. Le nom affiché cite une marque, mais l'adresse n'est pas celle de la marque.
        brands.brandInDisplayName(email.fromName()).ifPresent(brand -> {
            if (fromRegistrable.isPresent() && !brands.isOfficial(brand, fromRegistrable.get(), fromDomain)) {
                out.add(new Reason("DISPLAY_NAME_BRAND_MISMATCH", Severity.DANGER, 45,
                        "Le nom affiché « " + email.fromName() + " » ne correspond pas à l'adresse réelle ("
                                + email.fromAddress() + ")."));
            }
        });

        // 2. Le nom affiché contient lui-même une autre adresse e-mail.
        Matcher m = EMAIL_IN_TEXT.matcher(email.fromName());
        if (m.find() && !ParsedEmail.domainOf(m.group()).equals(fromDomain)) {
            out.add(new Reason("DISPLAY_NAME_OTHER_ADDRESS", Severity.DANGER, 40,
                    "Le nom affiché montre l'adresse " + m.group() + ", mais l'e-mail vient de " + email.fromAddress() + "."));
        }

        // 3. Le domaine de l'expéditeur imite une marque (paypa1.com).
        senderDomainCheck.impersonation(fromDomain).ifPresent(out::add);

        // 4. Les réponses partent vers un autre domaine que l'expéditeur affiché.
        if (email.replyToAddress() != null) {
            Optional<String> replyRegistrable = registrable(ParsedEmail.domainOf(email.replyToAddress()));
            if (replyRegistrable.isPresent() && fromRegistrable.isPresent()
                    && !replyRegistrable.get().equals(fromRegistrable.get())) {
                out.add(new Reason("REPLY_TO_MISMATCH", Severity.WARNING, 20,
                        "Si vous répondez, votre message partira vers " + email.replyToAddress()
                                + ", pas vers l'expéditeur affiché."));
            }
        }

        // 5. Le domaine de l'expéditeur imite celui du destinataire (arnaque au président, fausse facture).
        for (String to : email.toAddresses()) {
            String toDomain = ParsedEmail.domainOf(to);
            if (FREE_MAIL.contains(toDomain) || toDomain.equals(fromDomain)) {
                continue;
            }
            if (SenderDomainCheck.looksLike(fromDomain, toDomain)) {
                out.add(new Reason("LOOKALIKE_RECIPIENT_DOMAIN", Severity.DANGER, 45,
                        "L'expéditeur utilise le domaine " + fromDomain + ", qui imite le vôtre (" + toDomain + ")."));
                break;
            }
        }
        return out;
    }

    private static Optional<String> registrable(String domain) {
        try {
            return Optional.of(ParsedUrl.parse("https://" + domain + "/").registrableDomain());
        } catch (InvalidUrlException e) {
            return Optional.empty();
        }
    }

    private static String hostOf(String url) {
        try {
            return ParsedUrl.parse(url).asciiHost();
        } catch (InvalidUrlException e) {
            return url;
        }
    }

    private static String shorten(String s) {
        return s.length() > 60 ? s.substring(0, 57) + "…" : s;
    }

    private static String lowerFirst(String s) {
        return s.isEmpty() ? s : Character.toLowerCase(s.charAt(0)) + s.substring(1);
    }

    static String lower(String s) {
        return s.toLowerCase(Locale.ROOT);
    }
}
