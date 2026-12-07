package dev.vigie.analysis.url;

import dev.vigie.domain.Analysis;
import dev.vigie.domain.Reason;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Optional;

@Service
public class UrlAnalyzer {

    private final List<UrlRule> rules;

    public UrlAnalyzer() {
        this(UrlRules.all(BrandCatalog.defaults()));
    }

    UrlAnalyzer(List<UrlRule> rules) {
        this.rules = rules;
    }

    public Analysis analyze(String rawUrl) {
        ParsedUrl url = ParsedUrl.parse(rawUrl);
        List<Reason> reasons = rules.stream()
                .map(rule -> rule.check(url))
                .flatMap(Optional::stream)
                .toList();
        return Analysis.partial(reasons);
    }
}
