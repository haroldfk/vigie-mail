package dev.vigie.analysis.reputation;

/** Un service externe qui sait si un lien est connu comme malveillant. */
public interface ReputationProvider {

    String name();

    /** Faux quand la clé d'API n'est pas configurée : le service est alors ignoré. */
    boolean enabled();

    /**
     * Interroge le service. Peut lever une exception en cas d'erreur réseau :
     * {@link ReputationService} la transforme en {@link ReputationVerdict#UNKNOWN}.
     */
    ReputationResult check(String url);
}
