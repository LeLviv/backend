package ua.garage.lelviv.outages.parser;

import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.core.JsonParser;
import tools.jackson.core.JsonToken;
import tools.jackson.databind.json.JsonMapper;
import ua.garage.lelviv.outages.exception.LoeOutagesParseException;

/**
 * Streaming JSON parser for LOE {@code /api/menus} responses (both plain JSON array and Hydra object).
 * Skips {@code Arhiv.children} via {@link JsonParser#skipChildren()} without buffering the ~1.8 MB payload.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class LoeMenuStreamParser {

    private static final String TODAY_NAME = "Today";
    private static final String TOMORROW_NAME = "Tomorrow";
    private static final Set<String> SCHEDULE_NAMES = Set.of(TODAY_NAME, TOMORROW_NAME);

    private final JsonMapper jsonMapper;

    public Optional<LoeMenuItemRaw> extractMenuItem(InputStream inputStream, String targetName) {
        Map<String, LoeMenuItemRaw> found = extractMenuItems(inputStream, Set.of(targetName));
        Optional<LoeMenuItemRaw> result = Optional.ofNullable(found.get(targetName.toLowerCase()));
        if (result.isEmpty()) {
            log.warn("Menu item '{}' was not found in LOE response", targetName);
        }
        return result;
    }

    public LoeMenusRaw extractTodayAndTomorrow(InputStream inputStream) {
        Map<String, LoeMenuItemRaw> found = extractMenuItems(inputStream, SCHEDULE_NAMES);
        LoeMenuItemRaw today = found.get(TODAY_NAME.toLowerCase());
        LoeMenuItemRaw tomorrow = found.get(TOMORROW_NAME.toLowerCase());
        if (today == null) {
            log.warn("Menu item '{}' was not found in LOE response", TODAY_NAME);
        }
        return new LoeMenusRaw(today, tomorrow);
    }

    private Map<String, LoeMenuItemRaw> extractMenuItems(InputStream inputStream, Set<String> targetNames) {
        if (inputStream == null) {
            throw new LoeOutagesParseException("Response input stream must not be null");
        }
        Set<String> remaining = new java.util.HashSet<>();
        for (String name : targetNames) {
            remaining.add(name.toLowerCase());
        }
        Map<String, LoeMenuItemRaw> collected = new HashMap<>();

        try (JsonParser parser = jsonMapper.createParser(inputStream)) {
            JsonToken rootToken = parser.nextToken();
            if (rootToken == null) {
                throw new LoeOutagesParseException("Expected JSON object or array at root of LOE response");
            }
            switch (rootToken) {
                case START_ARRAY -> scanMembersArray(parser, remaining, collected);
                case START_OBJECT -> scanRootObject(parser, remaining, collected);
                default -> throw new LoeOutagesParseException("Expected JSON object or array at root of LOE response");
            }
            return collected;
        } catch (JacksonException ex) {
            log.error("Failed to stream-parse LOE menus JSON for {}: {}", targetNames, ex.getMessage(), ex);
            throw new LoeOutagesParseException("Failed to parse LOE menus JSON response", ex);
        }
    }

    private void scanRootObject(JsonParser parser, Set<String> remaining, Map<String, LoeMenuItemRaw> collected) {
        while (!remaining.isEmpty() && parser.nextToken() != JsonToken.END_OBJECT) {
            if (parser.currentToken() == null) {
                break;
            }
            String fieldName = parser.currentName();
            parser.nextToken();
            if ("hydra:member".equals(fieldName) && parser.currentToken() == JsonToken.START_ARRAY) {
                scanMembersArray(parser, remaining, collected);
            } else {
                parser.skipChildren();
            }
        }
    }

    private void scanMembersArray(JsonParser parser, Set<String> remaining, Map<String, LoeMenuItemRaw> collected) {
        while (!remaining.isEmpty() && parser.nextToken() != JsonToken.END_ARRAY) {
            if (parser.currentToken() == JsonToken.START_OBJECT) {
                scanMenuObject(parser, remaining, collected);
            } else {
                parser.skipChildren();
            }
        }
    }

    private void scanMenuObject(JsonParser parser, Set<String> remaining, Map<String, LoeMenuItemRaw> collected) {
        while (!remaining.isEmpty() && parser.nextToken() != JsonToken.END_OBJECT) {
            String fieldName = parser.currentName();
            parser.nextToken();
            if ("menuItems".equals(fieldName) && parser.currentToken() == JsonToken.START_ARRAY) {
                scanMenuItemsArray(parser, remaining, collected);
            } else {
                parser.skipChildren();
            }
        }
    }

    private void scanMenuItemsArray(JsonParser parser, Set<String> remaining, Map<String, LoeMenuItemRaw> collected) {
        while (!remaining.isEmpty() && parser.nextToken() != JsonToken.END_ARRAY) {
            if (parser.currentToken() == JsonToken.START_OBJECT) {
                LoeMenuItemRaw item = readMenuItem(parser);
                String key = item.name() != null ? item.name().toLowerCase() : null;
                if (key != null && remaining.remove(key)) {
                    log.debug("Extracted menu item '{}' via streaming parser", item.name());
                    collected.put(key, item);
                } else {
                    log.trace("Skipped menu item '{}'", item.name());
                }
            } else {
                parser.skipChildren();
            }
        }
    }

    private LoeMenuItemRaw readMenuItem(JsonParser parser) {
        String name = null;
        String rawHtml = null;
        String rawMobileHtml = null;

        while (parser.nextToken() != JsonToken.END_OBJECT) {
            String fieldName = parser.currentName();
            JsonToken valueToken = parser.nextToken();
            if (valueToken == JsonToken.VALUE_NULL) {
                continue;
            }
            switch (fieldName) {
                case "name" -> name = parser.getString();
                case "rawHtml" -> rawHtml = parser.getString();
                case "rawMobileHtml" -> rawMobileHtml = parser.getString();
                default -> parser.skipChildren();
            }
        }

        String effectiveHtml = (rawHtml != null && !rawHtml.isBlank()) ? rawHtml : rawMobileHtml;
        return new LoeMenuItemRaw(name, effectiveHtml);
    }
}
