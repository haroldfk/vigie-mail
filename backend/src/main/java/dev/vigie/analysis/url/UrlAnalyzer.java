package dev.vigie.analysis.url;

import dev.vigie.analysis.reputation.ReputationResult;
import dev.vigie.analysis.reputation.ReputationService;
import dev.vigie.domain.Analysis;
import dev.vigie.domain.AnalysisStatus;
import dev.vigie.domain.Reason;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Analyse d'un lien en deux étapes :
 * 1. règles locales, instantanées (imitation de marque, adresse IP...) ;
 * 2. réputation auprès d'URLhaus et de Google Safe Browsing, avec un délai maximum.
 *
 * Le statut est COMPLETE quand tous les services actifs ont répondu, PARTIAL sinon
 * (aucune clé configurée, service lent ou en erreur).
 */
@Service
public class UrlAnalyzer {

    private final List<UrlRule> rules;
    private final ReputationService reputation;

    /** Règles locales seulement, sans service externe. */
    public UrlAnalyzer() {
        this(UrlRules.all(BrandCatalog.defaults()), ReputationService.disabled());
    }

    @Autowired
    public UrlAnalyzer(ReputationService reputation) {
        this(UrlRules.all(BrandCatalog.defaults()), reputation);
    }

    UrlAnalyzer(List<UrlRule> rules, ReputationService reputation) {
        this.rules = rules;
        this.reputation = reputation;
    }

    public Analysis analyze(String rawUrl) {
        ParsedUrl url = ParsedUrl.parse(rawUrl);
        List<Reason> reasons = new ArrayList<>(rules.stream()
                .map(rule -> rule.check(url))
                .flatMap(Optional::stream)
                .toList());

        List<ReputationResult> results = reputation.check(url.original());
        results.stream().map(ReputationResult::reason).flatMap(Optional::stream).forEach(reasons::add);

        boolean complete = reputation.hasProviders() && results.stream().allMatch(ReputationResult::answered);
        // La raison la plus grave en premier : c'est celle que le panneau affiche en haut.
        reasons.sort(Comparator.comparing(Reason::severity).reversed().thenComparing(Reason::points, Comparator.reverseOrder()));
        return Analysis.of(reasons, complete ? AnalysisStatus.COMPLETE : AnalysisStatus.PARTIAL);
    }
}
