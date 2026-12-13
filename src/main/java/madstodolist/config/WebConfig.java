package madstodolist.config;

import madstodolist.github.SincronizacionGitHubInterceptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.LocaleResolver;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.servlet.i18n.CookieLocaleResolver;

import java.util.Locale;
import java.util.Set;

@Configuration
public class WebConfig implements WebMvcConfigurer {

    // Idioma por defecto: siempre español, aunque el navegador pida otro
    public static final Locale IDIOMA_POR_DEFECTO = new Locale("es");
    public static final String COOKIE_IDIOMA = "idioma";
    public static final int DURACION_COOKIE_IDIOMA = 365 * 24 * 60 * 60;
    private static final Set<String> IDIOMAS = Set.of("es", "en");

    @Autowired
    private SincronizacionGitHubInterceptor sincronizacionGitHubInterceptor;

    // Sincronización con GitHub de los equipos conectados
    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(sincronizacionGitHubInterceptor).addPathPatterns("/equipos/**", "/categorias/**");
    }

    // Idiomas de la interfaz (códigos de la cookie y de /idioma/{codigo})
    public static boolean esIdiomaDisponible(String codigo) {
        return IDIOMAS.contains(codigo);
    }

    // Idioma de la interfaz, guardado en la cookie «idioma» durante un año (ver IdiomaController).
    // Sin cookie, o con un valor que no es uno de los idiomas disponibles, la app sale en
    // español: nunca en el idioma del navegador ni con un error.
    @Bean
    public LocaleResolver localeResolver() {
        CookieLocaleResolver resolver = new CookieLocaleResolver() {
            @Override
            protected Locale parseLocaleValue(String valor) {
                return esIdiomaDisponible(valor) ? new Locale(valor) : null;
            }
        };
        resolver.setCookieName(COOKIE_IDIOMA);
        resolver.setCookieMaxAge(DURACION_COOKIE_IDIOMA);
        resolver.setDefaultLocale(IDIOMA_POR_DEFECTO);
        resolver.setRejectInvalidCookies(false);
        return resolver;
    }
}
