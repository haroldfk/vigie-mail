package dev.vigie.analysis.url;

import dev.vigie.domain.Reason;
import dev.vigie.domain.Severity;

import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Détecte un domaine qui se fait passer pour une marque, du signe le plus net au moins net :
 * 1. le nom de la marque écrit tel quel (« paypal-securite.com ») ;
 * 2. le nom déguisé avec des caractères sosies (« paypa1.com », « rnicrosoft.com », « pаypal.com » en cyrillique) ;
 * 3. une faute de frappe : une lettre ajoutée, oubliée, changée ou inversée (« microsfot.com »).
 */
final class BrandImpersonationRule implements UrlRule {

    /** En dessous, un nom de marque est trop court : trop de mots courants sont à une lettre près. */
    private static final int MIN_LENGTH_FOR_TYPO = 6;

    /** À partir de cette longueur, la marque est cherchée partout dans le mot, et une faute de frappe est un signal fort. */
    private static final int LONG_NAME = 7;

    private final BrandCatalog brands;

    BrandImpersonationRule(BrandCatalog brands) {
        this.brands = brands;
    }

    @Override
    public Optional<Reason> check(ParsedUrl url) {
        String unicodeHost = url.unicodeHost();
        String[] written = unicodeHost.split("[.-]");
        Set<String> readHosts = readings(unicodeHost);
        List<String[]> readings = readHosts.stream().map(r -> r.split("[.-]")).toList();
        List<String> candidates = brands.brands().stream()
                .filter(brand -> !brands.isOfficial(brand, url.registrableDomain(), url.asciiHost()))
                .toList();

        for (String brand : candidates) {
            if (mentions(written, brand)) {
                return Optional.of(new Reason("BRAND_IMPERSONATION", Severity.DANGER, 45,
                        "Le lien utilise le nom « " + brand + " » mais ne mène pas à un site officiel de la marque ("
                                + url.registrableDomain() + ")."));
            }
        }
        for (String brand : candidates) {
            if (readings.stream().anyMatch(words -> mentions(words, brand) || mentionsWithSwappedIAndL(words, brand))) {
                return Optional.of(new Reason("BRAND_IMPERSONATION", Severity.DANGER, 45,
                        "Le nom du site imite « " + brand + " » avec des caractères qui se ressemblent ("
                                + url.registrableDomain() + ")."));
            }
        }
        // Le domaine officiel d'une marque n'est pas une faute de frappe d'une autre.
        if (candidates.size() < brands.brands().size()) {
            return Optional.empty();
        }
        for (String brand : candidates) {
            if (readHosts.stream().anyMatch(host -> hasTypoOf(host, brand))) {
                boolean strong = brand.length() >= LONG_NAME;
                return Optional.of(new Reason("BRAND_IMPERSONATION", strong ? Severity.DANGER : Severity.WARNING,
                        strong ? 45 : 30,
                        "Le nom du site ressemble à « " + brand + " » à une lettre près ("
                                + url.registrableDomain() + ")."));
            }
        }
        return Optional.empty();
    }

    /**
     * Un mot qui commence par la marque (« paypal-securite », « amazonfr »), ou, pour les noms longs,
     * qui la contient. Les noms courts comme « apple » ne sont cherchés qu'en début de mot, pour ne pas
     * signaler « pineapple.com ».
     */
    private boolean mentions(String[] words, String brand) {
        for (String word : words) {
            if (brands.isUnrelatedWord(brand, word)) {
                continue;
            }
            if (word.startsWith(brand) || (brand.length() >= LONG_NAME && word.contains(brand))) {
                return true;
            }
        }
        return brand.length() >= LONG_NAME && String.join("", words).contains(brand);
    }

    /** « paypaI.com » avec un i majuscule se lit « paypal.com » : i et l sont alors confondus. */
    private boolean mentionsWithSwappedIAndL(String[] words, String brand) {
        String foldedBrand = brand.replace('i', 'l');
        if (brand.length() < MIN_LENGTH_FOR_TYPO || foldedBrand.indexOf('l') < 0) {
            return false;
        }
        String[] folded = Arrays.stream(words).map(w -> w.replace('i', 'l')).toArray(String[]::new);
        return mentions(folded, foldedBrand);
    }

    private boolean hasTypoOf(String host, String brand) {
        if (brand.length() < MIN_LENGTH_FOR_TYPO) {
            return false;
        }
        int tld = host.lastIndexOf('.');
        for (String label : (tld < 0 ? host : host.substring(0, tld)).split("\\.")) {
            // Le label entier sans tirets, pour « societe-generalle » ; puis chaque mot.
            if (isTypo(label.replace("-", ""), brand)
                    || Arrays.stream(label.split("-")).anyMatch(word -> isTypo(word, brand))) {
                return true;
            }
        }
        return false;
    }

    /** Même première lettre : les imitations la gardent, et cela écarte « grange » pour « orange ». */
    private boolean isTypo(String word, String brand) {
        return !word.isEmpty() && word.charAt(0) == brand.charAt(0)
                && !brands.isUnrelatedWord(brand, word)
                && isOneEditAway(word, brand);
    }

    /** Une seule lettre ajoutée, oubliée ou changée, ou deux lettres voisines inversées. */
    static boolean isOneEditAway(String a, String b) {
        if (a.equals(b) || Math.abs(a.length() - b.length()) > 1) {
            return false;
        }
        int start = 0;
        int shortest = Math.min(a.length(), b.length());
        while (start < shortest && a.charAt(start) == b.charAt(start)) {
            start++;
        }
        int endA = a.length();
        int endB = b.length();
        while (endA > start && endB > start && a.charAt(endA - 1) == b.charAt(endB - 1)) {
            endA--;
            endB--;
        }
        int restA = endA - start;
        int restB = endB - start;
        boolean swapped = restA == 2 && restB == 2
                && a.charAt(start) == b.charAt(start + 1) && a.charAt(start + 1) == b.charAt(start);
        return swapped || (restA <= 1 && restB <= 1);
    }

    /**
     * Les façons de lire un nom écrit avec des caractères sosies : 0→o, 3→e, 4→a, 5→s, 1→l ou i,
     * « rn »→m, « vv »→w, et les lettres d'autres alphabets.
     */
    static Set<String> readings(String host) {
        String latin = Homoglyphs.toLatin(host)
                .replace('0', 'o').replace('3', 'e').replace('4', 'a').replace('5', 's');
        Set<String> readings = new LinkedHashSet<>();
        for (char one : new char[]{'l', 'i'}) {
            String reading = latin.replace('1', one);
            readings.add(reading);
            readings.add(reading.replace("rn", "m").replace("vv", "w"));
        }
        return readings;
    }
}
