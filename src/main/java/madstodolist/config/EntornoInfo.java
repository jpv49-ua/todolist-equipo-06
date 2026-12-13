package madstodolist.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.i18n.LocaleContext;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.Locale;

// Perfil activo y base de datos a la que está conectada la aplicación, para
// mostrarlos en las plantillas con ${@entornoInfo...}: el detalle en la página
// Acerca de y una etiqueta en el menú (salvo en producción). También la versión
// de la aplicación, la del pom.xml, que sale en el login y en Acerca de.
// Nunca se muestran el usuario, la contraseña ni los parámetros de la conexión.
// Los textos («en memoria», «desconocida») salen en el idioma de la petición y, fuera de una
// petición (o en los tests de la clase), en español aunque el sistema esté en otro idioma.
@Component
public class EntornoInfo {

    static final String PERFIL_PRODUCCION = "postgres-prod";

    private final Environment environment;
    private final String urlBaseDatos;
    private final String version;

    // app.version la rellena Maven al compilar con la <version> del pom.xml (app.version=@project.version@)
    public EntornoInfo(Environment environment, @Value("${spring.datasource.url:}") String urlBaseDatos,
                       @Value("${app.version:}") String version) {
        this.environment = environment;
        this.urlBaseDatos = urlBaseDatos;
        this.version = version;
    }

    // Perfiles activos separados por comas, o "default" si no hay ninguno
    public String getPerfil() {
        String[] perfiles = environment.getActiveProfiles();
        return perfiles.length == 0 ? "default" : String.join(", ", perfiles);
    }

    public String getBaseDatos() {
        return describirBaseDatos(urlBaseDatos, idiomaPeticion());
    }

    // Texto corto para el menú, p.ej. "dev · H2"
    public String getEtiqueta() {
        return getPerfil() + " · " + motor(urlBaseDatos, idiomaPeticion());
    }

    // Versión de la aplicación, p.ej. "1.4.0-SNAPSHOT"
    public String getVersion() {
        return version;
    }

    public boolean isProduccion() {
        return Arrays.asList(environment.getActiveProfiles()).contains(PERFIL_PRODUCCION);
    }

    // Describe una URL JDBC sin sus parámetros, p.ej.
    //   jdbc:h2:mem:dev                         -> H2 en memoria (dev)
    //   jdbc:postgresql://localhost:5432/mads   -> PostgreSQL (localhost:5432/mads)
    static String describirBaseDatos(String url) {
        return describirBaseDatos(url, WebConfig.IDIOMA_POR_DEFECTO);
    }

    static String describirBaseDatos(String url, Locale idioma) {
        if (url == null || url.isEmpty()) return Mensajes.enIdioma(idioma, "entorno.desconocida");
        String sinParametros = url.split("[?;]", 2)[0];
        if (sinParametros.startsWith("jdbc:h2:mem:")) {
            return Mensajes.enIdioma(idioma, "entorno.h2EnMemoria", sinParametros.substring("jdbc:h2:mem:".length()));
        }
        if (sinParametros.startsWith("jdbc:postgresql://")) {
            return "PostgreSQL (" + sinParametros.substring("jdbc:postgresql://".length()) + ")";
        }
        return motor(url, idioma);
    }

    // El idioma de la petición en curso; sin petición, el español (no el idioma del sistema)
    private static Locale idiomaPeticion() {
        LocaleContext contexto = LocaleContextHolder.getLocaleContext();
        Locale idioma = contexto == null ? null : contexto.getLocale();
        return idioma == null ? WebConfig.IDIOMA_POR_DEFECTO : idioma;
    }

    // Nombre del motor de base de datos a partir de la URL JDBC
    private static String motor(String url, Locale idioma) {
        if (url == null || !url.startsWith("jdbc:")) return Mensajes.enIdioma(idioma, "entorno.desconocida");
        String motor = url.substring("jdbc:".length()).split(":", 2)[0];
        switch (motor) {
            case "h2": return "H2";
            case "postgresql": return "PostgreSQL";
            default: return motor.isEmpty() ? Mensajes.enIdioma(idioma, "entorno.desconocida") : motor;
        }
    }
}
