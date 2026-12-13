package ua.garage.lelviv.bus_routes.config;

import java.net.http.HttpClient;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.http.converter.protobuf.ProtobufHttpMessageConverter;
import org.springframework.web.client.RestClient;
import ua.garage.lelviv.bus_routes.exception.VehicleProviderException;

@Configuration
@EnableConfigurationProperties(VehicleProviderProperties.class)
public class VehicleClientConfig {

    @Bean
    public RestClient openVehicleRestClient(VehicleProviderProperties config) {
        return createRestClient(config);
    }

    private RestClient createRestClient(VehicleProviderProperties config) {
        var httpClient = HttpClient.newBuilder()
                .connectTimeout(config.connectTimeout())
                .followRedirects(HttpClient.Redirect.NORMAL)
                .build();

        var requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(config.readTimeout());

        return RestClient.builder()
                .baseUrl(config.baseUrl())
                .requestFactory(requestFactory)
                .configureMessageConverters(
                        converters -> converters.addCustomConverter(new ProtobufHttpMessageConverter()))
                .defaultHeader(HttpHeaders.ACCEPT, MediaType.APPLICATION_PROTOBUF_VALUE)
                .defaultStatusHandler(HttpStatusCode::isError, (_, response) -> {
                    throw new VehicleProviderException(
                            "Vehicle Provider failed with status code " + response.getStatusCode());
                })
                .build();
    }

    @Bean
    public RestClient gtfsStaticRestClient(GtfsStaticProperties properties) {
        HttpClient httpClient = HttpClient.newBuilder()
                .followRedirects(HttpClient.Redirect.NORMAL)
                .connectTimeout(properties.connectTimeout())
                .build();

        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(properties.readTimeout());

        return RestClient.builder()
                .requestFactory(requestFactory)
                .defaultHeader(HttpHeaders.ACCEPT, MediaType.APPLICATION_OCTET_STREAM_VALUE, MediaType.ALL_VALUE)
                .defaultHeader(HttpHeaders.USER_AGENT, "gtfs-static-downloader/1.0")
                .build();
    }
}
