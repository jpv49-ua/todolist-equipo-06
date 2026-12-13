package madstodolist.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

// Tareas programadas: la sincronización con GitHub de los equipos conectados (cada 5 minutos,
// app.github.sincronizar-cada)
@Configuration
@EnableScheduling
public class SincronizacionConfig {
}
