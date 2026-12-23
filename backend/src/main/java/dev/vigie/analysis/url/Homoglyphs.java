package dev.vigie.analysis.url;

import java.text.Normalizer;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * Lettres d'autres alphabets qui ressemblent à des lettres latines (homoglyphes).
 * Sous-ensemble utile de la table « confusables » d'Unicode (UTS #39), limité aux minuscules :
 * les noms de domaine sont toujours comparés en minuscules.
 */
final class Homoglyphs {

    private static final Map<Integer, String> LATIN_LOOKALIKES = Map.ofEntries(
            // Cyrillique
            entry(0x0430, "a"), entry(0x0432, "b"), entry(0x0435, "e"), entry(0x043A, "k"),
            entry(0x043C, "m"), entry(0x043D, "h"), entry(0x043E, "o"), entry(0x043F, "n"),
            entry(0x0440, "p"), entry(0x0441, "c"), entry(0x0442, "t"), entry(0x0443, "y"),
            entry(0x0445, "x"), entry(0x0455, "s"), entry(0x0456, "i"), entry(0x0458, "j"),
            entry(0x04BB, "h"), entry(0x04CF, "l"), entry(0x0501, "d"), entry(0x051B, "q"),
            entry(0x051D, "w"),
            // Grec
            entry(0x03B1, "a"), entry(0x03B5, "e"), entry(0x03B7, "n"), entry(0x03B9, "i"),
            entry(0x03BA, "k"), entry(0x03BD, "v"), entry(0x03BF, "o"), entry(0x03C1, "p"),
            entry(0x03C4, "t"), entry(0x03C5, "u"), entry(0x03C7, "x"), entry(0x03C9, "w"),
            // Latin étendu, que la décomposition des accents ne ramène pas à une lettre simple
            entry(0x0131, "i"), entry(0x0142, "l"), entry(0x00F8, "o"), entry(0x0111, "d"),
            entry(0x0251, "a"), entry(0x0261, "g"), entry(0x0269, "i"));

    /** Alphabets dont les lettres se confondent : un vrai nom n'en mélange pas deux dans un même mot. */
    private static final Set<Character.UnicodeScript> CONFUSABLE_SCRIPTS = EnumSet.of(
            Character.UnicodeScript.LATIN, Character.UnicodeScript.CYRILLIC, Character.UnicodeScript.GREEK,
            Character.UnicodeScript.ARMENIAN, Character.UnicodeScript.CHEROKEE);

    private Homoglyphs() {
    }

    private static Map.Entry<Integer, String> entry(int codePoint, String latin) {
        return Map.entry(codePoint, latin);
    }

    /** Ce que l'œil lit : accents retirés et lettres sosies remplacées par la lettre latine. */
    static String toLatin(String s) {
        String withoutAccents = Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}", "");
        StringBuilder out = new StringBuilder(withoutAccents.length());
        withoutAccents.codePoints().forEach(cp -> {
            String latin = LATIN_LOOKALIKES.get(cp);
            if (latin != null) {
                out.append(latin);
            } else {
                out.appendCodePoint(cp);
            }
        });
        return out.toString();
    }

    /** Vrai si le mot mélange des alphabets qui se ressemblent, comme « pаypal » avec un « а » cyrillique. */
    static boolean mixesConfusableScripts(String label) {
        return label.codePoints()
                .mapToObj(Character.UnicodeScript::of)
                .filter(CONFUSABLE_SCRIPTS::contains)
                .distinct()
                .count() > 1;
    }

    /** Vrai si toutes les lettres sont latines, accents compris (« crédit », « café »). */
    static boolean isLatinOnly(String s) {
        return s.codePoints()
                .filter(Character::isLetter)
                .allMatch(cp -> Character.UnicodeScript.of(cp) == Character.UnicodeScript.LATIN);
    }
}
