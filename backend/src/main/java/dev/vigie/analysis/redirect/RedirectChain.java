package dev.vigie.analysis.redirect;

import java.util.List;

/**
 * Le chemin suivi par un lien, de l'adresse de départ à la destination finale.
 *
 * @param urls     toutes les adresses visitées, la première étant le lien d'origine
 * @param complete vrai si la destination finale a été atteinte (pas de délai dépassé, pas d'erreur)
 * @param blocked  vrai si une étape pointait vers une adresse interne, refusée par sécurité
 */
public record RedirectChain(List<String> urls, boolean complete, boolean blocked) {

    public String finalUrl() {
        return urls.getLast();
    }

    public int hops() {
        return urls.size() - 1;
    }

    public static RedirectChain notFollowed(String url) {
        return new RedirectChain(List.of(url), false, false);
    }
}
