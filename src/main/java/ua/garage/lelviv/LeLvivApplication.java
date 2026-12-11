package ua.garage.lelviv;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.scheduling.annotation.EnableScheduling;
import ua.garage.lelviv.authorization.config.JwtProperties;
import ua.garage.lelviv.payment.gateway.MonobankProperties;

@SpringBootApplication
@EnableConfigurationProperties({JwtProperties.class, MonobankProperties.class})
@EnableScheduling
public class LeLvivApplication {

    public static void main(String[] args) {

        SpringApplication.run(LeLvivApplication.class, args);
    }
}
