package ua.garage.lelviv.outages.parser;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;
import ua.garage.lelviv.outages.exception.LoeOutagesParseException;

class LoeMenuStreamParserTest {

    private final LoeMenuStreamParser parser =
            new LoeMenuStreamParser(JsonMapper.builder().build());

    @Test
    void extractMenuItemReturnsTodayAndSkipsArhivChildren() {
        String json = """
                {
                  "@context": "/api/contexts/Menu",
                  "@id": "/api/menus",
                  "@type": "hydra:Collection",
                  "hydra:totalItems": 1,
                  "hydra:member": [
                    {
                      "@id": "/api/menus/9",
                      "@type": "Menu",
                      "id": 9,
                      "type": "photo-grafic",
                      "menuItems": [
                        {
                          "id": 241,
                          "name": "Arhiv",
                          "children": [
                            {"id": 1193, "name": "Old entry", "rawHtml": "<div>old</div>"}
                          ],
                          "imageUrl": ""
                        },
                        {
                          "id": 238,
                          "name": "Today",
                          "slug": "/media/mobile.png",
                          "orders": 0,
                          "children": [],
                          "imageUrl": "/media/desktop.png",
                          "description": null,
                          "rawHtml": "<div><p><b>Графік погодинних відключень на 03.12.2026</b></p></div>",
                          "rawMobileHtml": "<div>mobile</div>"
                        }
                      ]
                    }
                  ]
                }
                """;

        Optional<LoeMenuItemRaw> result =
                parser.extractMenuItem(new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8)), "Today");

        assertThat(result).isPresent();
        assertThat(result.get().name()).isEqualTo("Today");
        assertThat(result.get().rawHtml()).contains("03.12.2026");
    }

    @Test
    void extractMenuItemFallsBackToRawMobileHtmlWhenRawHtmlBlank() {
        String json = """
                {
                  "hydra:member": [
                    {
                      "menuItems": [
                        {
                          "name": "Today",
                          "imageUrl": "/media/desktop.png",
                          "slug": "/media/mobile.png",
                          "rawHtml": "",
                          "rawMobileHtml": "<div>mobile-only</div>"
                        }
                      ]
                    }
                  ]
                }
                """;

        Optional<LoeMenuItemRaw> result =
                parser.extractMenuItem(new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8)), "Today");

        assertThat(result).isPresent();
        assertThat(result.get().rawHtml()).isEqualTo("<div>mobile-only</div>");
    }

    @Test
    void extractMenuItemReturnsEmptyWhenTargetNotFound() {
        String json = """
                {
                  "hydra:member": [
                    {
                      "menuItems": [
                        {"name": "Tomorrow", "children": []}
                      ]
                    }
                  ]
                }
                """;

        Optional<LoeMenuItemRaw> result =
                parser.extractMenuItem(new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8)), "Today");

        assertThat(result).isEmpty();
    }

    @Test
    void extractMenuItemSupportsPlainJsonArrayRoot() {
        String json = """
                [
                  {
                    "id": 9,
                    "type": "photo-grafic",
                    "menuItems": [
                      {
                        "id": 238,
                        "name": "Today",
                        "rawHtml": "<div>plain-json</div>"
                      }
                    ]
                  }
                ]
                """;

        Optional<LoeMenuItemRaw> result =
                parser.extractMenuItem(new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8)), "Today");

        assertThat(result).isPresent();
        assertThat(result.get().rawHtml()).isEqualTo("<div>plain-json</div>");
    }

    @Test
    void extractTodayAndTomorrowSkipsArhivAndReturnsBoth() {
        String json = """
                [
                  {
                    "id": 9,
                    "menuItems": [
                      {"name": "Today", "rawHtml": "<div>today</div>"},
                      {"name": "Arhiv", "children": [{"id": 1}, {"id": 2}]},
                      {"name": "Tomorrow", "rawHtml": "<div>tomorrow</div>"}
                    ]
                  }
                ]
                """;

        LoeMenusRaw result =
                parser.extractTodayAndTomorrow(new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8)));

        assertThat(result.today()).isNotNull();
        assertThat(result.today().rawHtml()).isEqualTo("<div>today</div>");
        assertThat(result.tomorrow()).isNotNull();
        assertThat(result.tomorrow().rawHtml()).isEqualTo("<div>tomorrow</div>");
    }

    @Test
    void extractMenuItemThrowsOnNullStreamOrMalformedJson() {
        assertThatThrownBy(() -> parser.extractMenuItem(null, "Today")).isInstanceOf(LoeOutagesParseException.class);

        ByteArrayInputStream badJson = new ByteArrayInputStream("{broken".getBytes(StandardCharsets.UTF_8));
        assertThatThrownBy(() -> parser.extractMenuItem(badJson, "Today")).isInstanceOf(LoeOutagesParseException.class);
    }
}
