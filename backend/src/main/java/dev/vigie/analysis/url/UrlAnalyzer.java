package dev.vigie.analysis.url;

import dev.vigie.analysis.redirect.RedirectChain;
import dev.vigie.analysis.redirect.RedirectResolver;
import dev.vigie.analysis.reputation.ReputationResult;
import dev.vigie.analysis.reputation.ReputationService;
import dev.vigie.domain.Analysis;
import dev.vigie.domain.AnalysisStatus;
import dev.vigie.domain.Reason;
import dev.vigie.domain.Severity;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Analyse d'un lien en trois étapes :
 * 1. suivi des redirections, pour connaître la vraie destination (liens raccourcis...) ;
 * 2. règles locales, instantanées, sur le lien d'origine et sur la destination finale ;
 * 3. réputation (URLhaus, Safe Browsing, âge du domaine) de la destination finale.
 *
 * Le statut est COMPLETE quand chaque étape externe active a abouti, PARTIAL sinon.
 */
@Service
public class UrlAnalyzer {

    static final int LONG_CHAIN = 3;

    private final List<UrlRule> rules;
    private final ReputationService reputation;
    private final RedirectResolver redirects;

    /** Règles locales seulement, sans appel réseau. */
    public UrlAnalyzer() {
        this(UrlRules.all(BrandCatalog.defaults()), ReputationService.disabled(), RedirectResolver.disabled());
    }

    public UrlAnalyzer(ReputationService reputation) {
        this(UrlRules.all(BrandCatalog.defaults()), reputation, RedirectResolver.disabled());
    }

    @Autowired
    public UrlAnalyzer(ReputationService reputation, RedirectResolver redirects) {
        this(UrlRules.all(BrandCatalog.defaults()), reputation, redirects);
    }

    UrlAnalyzer(List<UrlRule> rules, ReputationService reputation, RedirectResolver redirects) {
        this.rules = rules;
        this.reputation = reputation;
        this.redirects = redirects;
    }

    public Analysis analyze(String rawUrl) {
        ParsedUrl origin = ParsedUrl.parse(rawUrl);
        // Une raison par code : si l'origine et la destination déclenchent la même règle, on la garde une fois.
        Map<String, Reason> reasons = new LinkedHashMap<>();
        applyRules(origin, "").forEach(r -> reasons.putIfAbsent(r.code(), r));

        RedirectChain chain = redirects.resolve(origin.original());
        String target = origin.original();
        if (chain.hops() > 0) {
            Optional<ParsedUrl> destination = tryParse(chain.finalUrl());
            if (destination.isPresent() && !destination.get().asciiHost().equals(origin.asciiHost())) {
                ParsedUrl dest = destination.get();
                target = dest.original();
                reasons.putIfAbsent("REDIRECTS_TO", new Reason("REDIRECTS_TO", Severity.INFO, 0,
                        "Ce lien mène en réalité à " + dest.asciiHost() + "."));
                applyRules(dest, "Destination finale : ").forEach(r -> reasons.putIfAbsent(r.code(), r));
            }
            if (chain.hops() >= LONG_CHAIN) {
                reasons.putIfAbsent("LONG_REDIRECT_CHAIN", new Reason("LONG_REDIRECT_CHAIN", Severity.WARNING, 10,
                        "Le lien passe par " + chain.hops() + " redirections avant d'arriver : technique courante pour brouiller les pistes."));
            }
        }
        if (chain.blocked()) {
            reasons.putIfAbsent("REDIRECT_TO_INTERNAL", new Reason("REDIRECT_TO_INTERNAL", Severity.DANGER, 40,
                    "Le lien tente de rediriger vers une adresse de réseau interne."));
        }

        List<ReputationResult> results = reputation.check(target);
        results.stream().map(ReputationResult::reason).flatMap(Optional::stream)
                .forEach(r -> reasons.putIfAbsent(r.code(), r));

        boolean redirectsDone = !redirects.enabled() || chain.complete() || chain.blocked();
        boolean reputationDone = reputation.hasProviders() && results.stream().allMatch(ReputationResult::answered);
        boolean complete = redirectsDone && reputationDone;

        List<Reason> sorted = new ArrayList<>(reasons.values());
        // La raison la plus grave en premier : c'est celle que le panneau affiche en haut.
        sorted.sort(Comparator.comparing(Reason::severity).reversed().thenComparing(Reason::points, Comparator.reverseOrder()));
        return Analysis.of(sorted, complete ? AnalysisStatus.COMPLETE : AnalysisStatus.PARTIAL);
    }

    private List<Reason> applyRules(ParsedUrl url, String prefix) {
        return rules.stream()
                .map(rule -> rule.check(url))
                .flatMap(Optional::stream)
                .map(r -> prefix.isEmpty() ? r : new Reason(r.code(), r.severity(), r.points(), prefix + lowerFirst(r.message())))
                .toList();
    }

    private static String lowerFirst(String s) {
        return s.isEmpty() ? s : Character.toLowerCase(s.charAt(0)) + s.substring(1);
    }

    private static Optional<ParsedUrl> tryParse(String url) {
        try {
            return Optional.of(ParsedUrl.parse(url));
        } catch (InvalidUrlException e) {
            return Optional.empty();
        }
    }
}
