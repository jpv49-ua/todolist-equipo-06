package madstodolist.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

// Reloj de la aplicación, para saber qué día es hoy (p.ej., en las estadísticas).
// Los tests ponen uno fijo con un @TestConfiguration y @Primary.
@Configuration
public class RelojConfig {

    @Bean
    public Clock reloj() {
        return Clock.systemDefaultZone();
    }
}
