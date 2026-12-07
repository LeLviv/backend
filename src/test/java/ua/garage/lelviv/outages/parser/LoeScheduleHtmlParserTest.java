package ua.garage.lelviv.outages.parser;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import org.junit.jupiter.api.Test;
import ua.garage.lelviv.outages.dto.schedule.OutageIntervalDto;
import ua.garage.lelviv.outages.dto.schedule.OutageScheduleDto;
import ua.garage.lelviv.outages.exception.LoeOutagesParseException;

class LoeScheduleHtmlParserTest {

    private final LoeScheduleHtmlParser parser = new LoeScheduleHtmlParser();

    @Test
    void parseExtractsDateUpdatedAtAndAllGroupIntervals() {
        String rawHtml = """
                <div><p><b>Графік погодинних відключень на 03.12.2026</b></p>
                <p><b>Інформація станом на 20:44 02.12.2026</b></p>
                <p>Група 1.1. Електроенергії немає з 08:00 до 11:30, з 18:00 до 24:00.</p>
                <p>Група 1.2. Електроенергії немає з 11:30 до 15:00.</p>
                <p>Група 2.1. Електроенергія є.</p>
                </div>""";

        LoeMenuItemRaw raw = new LoeMenuItemRaw("Today", rawHtml);
        OutageScheduleDto dto = parser.parse(raw);

        assertThat(dto.date()).isEqualTo(LocalDate.of(2026, 12, 3));
        assertThat(dto.updatedAt()).isEqualTo(LocalDateTime.of(2026, 12, 2, 20, 44));
        assertThat(dto.groups()).hasSize(3);

        assertThat(dto.groups().get(0).group()).isEqualTo("1.1");
        assertThat(dto.groups().get(0).intervals())
                .containsExactly(
                        new OutageIntervalDto(LocalTime.of(8, 0), LocalTime.of(11, 30)),
                        new OutageIntervalDto(LocalTime.of(18, 0), LocalTime.MIDNIGHT));

        assertThat(dto.groups().get(1).group()).isEqualTo("1.2");
        assertThat(dto.groups().get(1).intervals())
                .containsExactly(new OutageIntervalDto(LocalTime.of(11, 30), LocalTime.of(15, 0)));

        assertThat(dto.groups().get(2).group()).isEqualTo("2.1");
        assertThat(dto.groups().get(2).intervals()).isEmpty();
    }

    @Test
    void parseThrowsWhenHtmlIsBlankOrMissingDate() {
        LoeMenuItemRaw blankHtml = new LoeMenuItemRaw("Today", "");
        assertThatThrownBy(() -> parser.parse(blankHtml)).isInstanceOf(LoeOutagesParseException.class);

        LoeMenuItemRaw missingDateHtml = new LoeMenuItemRaw("Today", "<p>No date here</p>");
        assertThatThrownBy(() -> parser.parse(missingDateHtml)).isInstanceOf(LoeOutagesParseException.class);
    }
}
