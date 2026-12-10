package dev.vigie.api;

import dev.vigie.analysis.email.EmailAnalyzer;
import dev.vigie.analysis.email.InvalidEmailException;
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

    /** Taille maximum d'un e-mail analysé : 5 Mo (les pièces jointes lourdes ne sont pas utiles ici). */
    static final int MAX_EMAIL_BYTES = 5 * 1024 * 1024;

    private final UrlAnalyzer urlAnalyzer;
    private final EmailAnalyzer emailAnalyzer;
    private final AnalysisStore store;

    public AnalysisController(UrlAnalyzer urlAnalyzer, EmailAnalyzer emailAnalyzer, AnalysisStore store) {
        this.urlAnalyzer = urlAnalyzer;
        this.emailAnalyzer = emailAnalyzer;
        this.store = store;
    }

    public record UrlRequest(@NotBlank @Size(max = 2048) String url) {
    }

    @PostMapping("/url")
    public ResponseEntity<Analysis> analyzeUrl(@Valid @RequestBody UrlRequest request) {
        Analysis analysis = store.save(urlAnalyzer.analyze(request.url()));
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(analysis);
    }

    /**
     * Analyse un e-mail complet, envoyé tel quel (fichier .eml) dans le corps de la requête.
     * Le contenu est lu en mémoire puis oublié : seul le verdict est conservé.
     */
    @PostMapping(path = "/email", consumes = {"message/rfc822", "application/octet-stream"})
    public ResponseEntity<Analysis> analyzeEmail(@RequestBody byte[] raw) {
        if (raw.length > MAX_EMAIL_BYTES) {
            throw new InvalidEmailException("L'e-mail dépasse 5 Mo.");
        }
        Analysis analysis = store.save(emailAnalyzer.analyze(raw));
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(analysis);
    }

    @GetMapping("/{id}")
    public ResponseEntity<Analysis> get(@PathVariable UUID id) {
        return store.find(id).map(ResponseEntity::ok).orElse(ResponseEntity.notFound().build());
    }
}
