package ua.garage.lelviv.vehicle.util;

import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

public final class LicensePlateNormalizer {

    private static final Pattern VALID_PLATE = Pattern.compile("^[A-Z0-9]{3,16}$");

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

    private LicensePlateNormalizer() {}

    public static String normalize(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("License plate can't be blank");
        }

        String cleaned = raw.trim().toUpperCase(Locale.ROOT);
        StringBuilder result = new StringBuilder(cleaned.length());

        for (int i = 0; i < cleaned.length(); i++) {
            char ch = cleaned.charAt(i);

            if (Character.isWhitespace(ch) || ch == '-') {
                continue;
            }
            result.append(CYRILLIC_TO_LATIN.getOrDefault(ch, ch));
        }

        String normalized = result.toString();

        if (!VALID_PLATE.matcher(normalized).matches()) {
            throw new IllegalArgumentException("License plate must contain 3 to 16 Latin letters or digits");
        }

        return normalized;
    }
}
