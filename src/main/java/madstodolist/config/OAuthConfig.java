package madstodolist.config;

import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestTemplate;

import java.time.Duration;

@Configuration
public class OAuthConfig {

    // Cliente HTTP para hablar con GitHub y Google al iniciar sesión.
    // Con tiempos límite, para que el login no se quede colgado si no responden.
    // Los tests lo sustituyen por un servidor simulado (MockRestServiceServer).
    @Bean
    public RestTemplate restTemplateOAuth(RestTemplateBuilder builder) {
        return builder
                .setConnectTimeout(Duration.ofSeconds(5))
                .setReadTimeout(Duration.ofSeconds(10))
                .build();
    }
}
