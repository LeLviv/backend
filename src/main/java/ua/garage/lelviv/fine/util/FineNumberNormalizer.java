package ua.garage.lelviv.fine.util;

import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

public final class FineNumberNormalizer {

    private static final Pattern VALID_NUMBER = Pattern.compile("^[A-Z0-9]{4,64}$");

    private static final Map<Character, Character> CYRILLIC_TO_LATIN = Map.ofEntries(
            Map.entry('А', 'A'),
            Map.entry('В', 'B'),
            Map.entry('Е', 'E'),
            Map.entry('І', 'I'),
            Map.entry('К', 'K'),
            Map.entry('М', 'M'),
            Map.entry('Н', 'H'),
            Map.entry('О', 'O'),
            Map.entry('Р', 'P'),
            Map.entry('С', 'C'),
            Map.entry('Т', 'T'),
            Map.entry('Х', 'X'));

    private FineNumberNormalizer() {}

    public static String normalize(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("Fine number must not be blank");
        }

        String cleaned = raw.trim().toUpperCase(Locale.ROOT);
        StringBuilder result = new StringBuilder(cleaned.length());

        for (int i = 0; i < cleaned.length(); i++) {
            char ch = cleaned.charAt(i);
            if (Character.isWhitespace(ch)
                    || Character.isSpaceChar(ch)
                    || ch == '-'
                    || ch == '\u2013'
                    || ch == '\u2014') {
                continue;
            }
            result.append(CYRILLIC_TO_LATIN.getOrDefault(ch, ch));
        }

        String normalized = result.toString();
        if (!VALID_NUMBER.matcher(normalized).matches()) {
            throw new IllegalArgumentException("Fine number must contain 4 to 64 letters or digits");
        }

        return normalized;
    }
}
