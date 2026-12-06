package ua.garage.lelviv.outages.controller;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import ua.garage.lelviv.common.exception.ExceptionProperties;
import ua.garage.lelviv.common.exception.ProblemDetailFactory;
import ua.garage.lelviv.outages.dto.location.BuildingGroupDto;
import ua.garage.lelviv.outages.dto.location.CityDto;
import ua.garage.lelviv.outages.dto.location.StreetDto;
import ua.garage.lelviv.outages.exception.LoeOutagesExceptionHandler;
import ua.garage.lelviv.outages.service.LoeLocationService;

@ExtendWith(MockitoExtension.class)
class OutageLocationsControllerTest {

    @Mock
    private LoeLocationService locationService;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        OutageLocationsController controller = new OutageLocationsController(locationService);
        LoeOutagesExceptionHandler exceptionHandler = new LoeOutagesExceptionHandler(
                new ProblemDetailFactory(new ExceptionProperties("https://lelviv.pp.ua/errors")));
        mockMvc = MockMvcBuilders.standaloneSetup(controller)
                .setControllerAdvice(exceptionHandler)
                .build();
    }

    @Test
    void getCitiesReturnsAllCities() throws Exception {
        when(locationService.getCities()).thenReturn(List.of(new CityDto(693, "Львів", "Львівська")));

        mockMvc.perform(get("/api/v1/outages/locations/cities"))
                .andExpect(status().isOk())
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "max-age=43200, private"))
                .andExpect(jsonPath("$[0].id").value(693))
                .andExpect(jsonPath("$[0].name").value("Львів"))
                .andExpect(jsonPath("$[0].otgName").value("Львівська"));
    }

    @Test
    void getStreetsReturnsStreetsForCity() throws Exception {
        when(locationService.getStreets(693)).thenReturn(List.of(new StreetDto(12446, "Наукова")));

        mockMvc.perform(get("/api/v1/outages/locations/cities/693/streets"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(12446))
                .andExpect(jsonPath("$[0].name").value("Наукова"));
    }

    @Test
    void getBuildingsReturnsBuildingsWithGroup() throws Exception {
        when(locationService.getBuildingsWithGroups(693, 12446)).thenReturn(List.of(new BuildingGroupDto("96", "3.1")));

        mockMvc.perform(get("/api/v1/outages/locations/cities/693/streets/12446/buildings"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].building").value("96"))
                .andExpect(jsonPath("$[0].group").value("3.1"));
    }
}
