package dev.vigie.api;

import dev.vigie.analysis.url.UrlAnalyzer;
import dev.vigie.domain.Analysis;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/analyses")
public class AnalysisController {

    private final UrlAnalyzer urlAnalyzer;
    private final AnalysisStore store;

    public AnalysisController(UrlAnalyzer urlAnalyzer, AnalysisStore store) {
        this.urlAnalyzer = urlAnalyzer;
        this.store = store;
    }

    public record UrlRequest(@NotBlank @Size(max = 2048) String url) {
    }

    @PostMapping("/url")
    public ResponseEntity<Analysis> analyzeUrl(@Valid @RequestBody UrlRequest request) {
        Analysis analysis = store.save(urlAnalyzer.analyze(request.url()));
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(analysis);
    }

    @GetMapping("/{id}")
    public ResponseEntity<Analysis> get(@PathVariable UUID id) {
        return store.find(id).map(ResponseEntity::ok).orElse(ResponseEntity.notFound().build());
    }
}
