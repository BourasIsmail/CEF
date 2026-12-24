package ma.entraidenationale.cef.auth;

import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import ma.entraidenationale.cef.common.BusinessRuleException;

/**
 * Règles de mot de passe.
 *
 * <ul>
 *   <li>Composition ({@code password.weak}) : 12 à 72 caractères (72 octets : limite de bcrypt), avec au moins une
 *       majuscule, une minuscule, un chiffre et un caractère spécial.</li>
 *   <li>Prévisibilité ({@code password.common}) : la vérification ignore accents, majuscules et caractères spéciaux et
 *       corrige les substitutions courantes ({@code @}→a, 0→o, 1→i, 3→e, 4→a, 5→s, 7→t). Refus : mots courants,
 *       4 caractères identiques d'affilée, 4 caractères consécutifs (1234, abcd, dcba), toute partie d'au moins
 *       4 lettres de l'adresse e-mail du compte, nom de la province du compte (français ou arabe).</li>
 * </ul>
 */
public final class PasswordPolicy {

    public static final int MIN_LENGTH = 12;
    public static final int MAX_LENGTH = 72; // bcrypt refuse / ignore au-delà de 72 octets

    private static final int PART_MIN = 4;

    private static final List<String> COMMON_WORDS = List.of(
            "entraide", "nationale", "cooperation", "password", "motdepasse", "azerty", "qwerty", "admin", "welcome",
            "bienvenue", "maroc", "soleil", "secret", "suivi", "beneficiaire", "collecte", "123456", "abcdef",
            "letmein", "iloveyou", "changeme", "000000", "111111", "formation", "filiere");

    private static final Map<Character, Character> SUBSTITUTIONS = Map.of(
            '@', 'a', '0', 'o', '1', 'i', '3', 'e', '4', 'a', '5', 's', '7', 't');

    private PasswordPolicy() {
    }

    /** Vérifie un mot de passe sans contexte de compte (ex. le mot de passe par défaut). */
    public static void check(String password) {
        check(password, null);
    }

    /**
     * @param email         adresse e-mail du compte (peut être nulle)
     * @param provinceNames noms de la province du compte, en français et en arabe (peuvent être vides)
     */
    public static void check(String password, String email, String... provinceNames) {
        if (password == null || password.length() < MIN_LENGTH || password.length() > MAX_LENGTH
                || password.getBytes(StandardCharsets.UTF_8).length > MAX_LENGTH
                || password.chars().noneMatch(Character::isUpperCase)
                || password.chars().noneMatch(Character::isLowerCase)
                || password.chars().noneMatch(Character::isDigit)
                || password.chars().allMatch(c -> Character.isLetterOrDigit(c))) {
            throw new BusinessRuleException("password.weak", "Le mot de passe doit comporter de " + MIN_LENGTH + " à "
                    + MAX_LENGTH + " caractères, avec au moins une majuscule, une minuscule, un chiffre et un caractère spécial");
        }
        String folded = fold(password);
        String plain = alnum(folded);
        String leet = alnum(substitute(folded));
        if (COMMON_WORDS.stream().anyMatch(w -> plain.contains(w) || leet.contains(w))
                || hasRepeat(folded) || hasSequence(folded)
                || containsAny(plain, leet, emailParts(email)) || containsAny(plain, leet, nameParts(provinceNames))) {
            throw new BusinessRuleException("password.common",
                    "Mot de passe trop prévisible (mot courant, suite de caractères, partie de l'e-mail ou nom de la province)");
        }
    }

    // ------------------------------------------------------------------ détection

    private static boolean containsAny(String plain, String leet, List<String> parts) {
        return parts.stream().anyMatch(p -> plain.contains(p) || leet.contains(p));
    }

    /** Quatre caractères identiques d'affilée (aaaa, 1111). */
    private static boolean hasRepeat(String s) {
        for (int i = 0; i + 3 < s.length(); i++) {
            char c = s.charAt(i);
            if (s.charAt(i + 1) == c && s.charAt(i + 2) == c && s.charAt(i + 3) == c) {
                return true;
            }
        }
        return false;
    }

    /** Quatre lettres (ou quatre chiffres) consécutives, en montant ou en descendant (1234, abcd, dcba). */
    private static boolean hasSequence(String s) {
        for (int i = 0; i + 3 < s.length(); i++) {
            boolean letters = true;
            boolean digits = true;
            for (int k = 0; k < 4; k++) {
                char c = s.charAt(i + k);
                letters &= c >= 'a' && c <= 'z';
                digits &= c >= '0' && c <= '9';
            }
            if (!letters && !digits) {
                continue;
            }
            int step = s.charAt(i + 1) - s.charAt(i);
            if ((step == 1 || step == -1) && s.charAt(i + 2) - s.charAt(i + 1) == step && s.charAt(i + 3) - s.charAt(i + 2) == step) {
                return true;
            }
        }
        return false;
    }

    /** Parties de l'adresse e-mail d'au moins 4 lettres (« taza » pour taza@entraide.ma). */
    private static List<String> emailParts(String email) {
        if (email == null) {
            return List.of();
        }
        return List.of(fold(email).split("[^a-z]+")).stream().filter(p -> p.length() >= PART_MIN).toList();
    }

    /** Nom complet (sans espaces) et chaque mot d'au moins 4 lettres des noms de province fournis. */
    private static List<String> nameParts(String... names) {
        if (names == null) {
            return List.of();
        }
        java.util.ArrayList<String> out = new java.util.ArrayList<>();
        for (String name : names) {
            if (name == null || name.isBlank()) {
                continue;
            }
            String folded = fold(name);
            String whole = alnum(folded);
            if (whole.length() >= PART_MIN) {
                out.add(whole);
            }
            for (String word : folded.split("[^\\p{L}\\p{N}]+")) {
                if (word.length() >= PART_MIN) {
                    out.add(word);
                }
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ normalisation

    /** Minuscules, sans accents. */
    private static String fold(String s) {
        return Normalizer.normalize(s, Normalizer.Form.NFD).replaceAll("\\p{M}+", "").toLowerCase(Locale.ROOT);
    }

    private static String substitute(String s) {
        StringBuilder sb = new StringBuilder(s.length());
        for (char c : s.toCharArray()) {
            sb.append(SUBSTITUTIONS.getOrDefault(c, c));
        }
        return sb.toString();
    }

    /** Ne garde que les lettres et les chiffres. */
    private static String alnum(String s) {
        return s.replaceAll("[^\\p{L}\\p{N}]", "");
    }
}
