package ua.garage.lelviv.outages.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.zip.GZIPOutputStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.json.JsonMapper;
import ua.garage.lelviv.outages.client.LoePowerApiClient;
import ua.garage.lelviv.outages.dto.location.BuildingGroupDto;
import ua.garage.lelviv.outages.dto.location.CityDto;
import ua.garage.lelviv.outages.dto.location.StreetDto;
import ua.garage.lelviv.outages.exception.LoeOutagesFetchException;

class LoeLocationServiceTest {

    private MockRestServiceServer mockServer;
    private LoeLocationService service;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://power-api.loe.lviv.ua");
        mockServer = MockRestServiceServer.bindTo(builder).build();
        service = new LoeLocationService(
                new LoePowerApiClient(builder.build(), JsonMapper.builder().build()));
    }

    @Test
    void getCitiesReturnsMappedCitiesWithOtg() {
        String json = """
                [
                  {"id": 693, "name": "Львів", "otg": {"name": "Львівська"}},
                  {"id": 694, "name": "Броди", "otg": null}
                ]
                """;
        mockServer
                .expect(requestTo("https://power-api.loe.lviv.ua/api/pw_cities?pagination=false"))
                .andRespond(withSuccess(json, MediaType.APPLICATION_JSON));

        List<CityDto> cities = service.getCities();

        assertThat(cities).containsExactly(new CityDto(693, "Львів", "Львівська"), new CityDto(694, "Броди", null));
        mockServer.verify();
    }

    @Test
    void getCitiesSupportsHydraCollectionObject() {
        String json = """
                {
                  "@context": "/api/contexts/PwCity",
                  "@type": "hydra:Collection",
                  "hydra:member": [
                    {"id": 693, "name": "Львів", "otg": {"name": "Львівська"}}
                  ]
                }
                """;
        mockServer
                .expect(requestTo("https://power-api.loe.lviv.ua/api/pw_cities?pagination=false"))
                .andRespond(withSuccess(json, MediaType.APPLICATION_JSON));

        List<CityDto> cities = service.getCities();

        assertThat(cities).containsExactly(new CityDto(693, "Львів", "Львівська"));
        mockServer.verify();
    }

    @Test
    void getStreetsReturnsStreetsForCity() {
        String json = """
                [{"id": 12446, "name": "Наукова"}]
                """;
        mockServer
                .expect(requestTo("https://power-api.loe.lviv.ua/api/pw_streets?pagination=false&city.id=693"))
                .andRespond(withSuccess(json, MediaType.APPLICATION_JSON));

        List<StreetDto> streets = service.getStreets(693);

        assertThat(streets).containsExactly(new StreetDto(12446, "Наукова"));
        mockServer.verify();
    }

    @Test
    void getBuildingsWithGroupsDeduplicatesAndFiltersBlankEntries() {
        String json = """
                [
                  {"buildingName": "96", "chergGpv": "3.1"},
                  {"buildingName": "96", "chergGpv": "3.1"},
                  {"buildingName": "98", "chergGpv": ""},
                  {"buildingName": "100", "chergGpv": "1.2"}
                ]
                """;
        mockServer
                .expect(requestTo(
                        "https://power-api.loe.lviv.ua/api/pw_accounts?pagination=false&city.id=693&street.id=12446"))
                .andRespond(withSuccess(json, MediaType.APPLICATION_JSON));

        List<BuildingGroupDto> buildings = service.getBuildingsWithGroups(693, 12446);

        assertThat(buildings).containsExactly(new BuildingGroupDto("96", "3.1"), new BuildingGroupDto("100", "1.2"));
        mockServer.verify();
    }

    @Test
    void getCitiesDecompressesGzipResponse() throws IOException {
        String json = """
                [{"id": 693, "name": "Львів", "otg": {"name": "Львівська"}}]
                """;
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (GZIPOutputStream gzipOut = new GZIPOutputStream(out)) {
            gzipOut.write(json.getBytes(StandardCharsets.UTF_8));
        }
        HttpHeaders headers = new HttpHeaders();
        headers.add(HttpHeaders.CONTENT_ENCODING, "gzip");

        mockServer
                .expect(requestTo("https://power-api.loe.lviv.ua/api/pw_cities?pagination=false"))
                .andRespond(withSuccess(out.toByteArray(), MediaType.APPLICATION_JSON)
                        .headers(headers));

        List<CityDto> cities = service.getCities();

        assertThat(cities).containsExactly(new CityDto(693, "Львів", "Львівська"));
        mockServer.verify();
    }

    @Test
    void getCitiesThrowsFetchExceptionOnServerError() {
        mockServer
                .expect(requestTo("https://power-api.loe.lviv.ua/api/pw_cities?pagination=false"))
                .andRespond(withServerError());

        assertThatThrownBy(() -> service.getCities()).isInstanceOf(LoeOutagesFetchException.class);
        mockServer.verify();
    }
}
