package madstodolist.config;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.mock.env.MockEnvironment;

import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

// La descripción de la base de datos (página Acerca de y etiqueta del menú) sale en el idioma de
// la petición y, fuera de una petición, en español aunque el sistema esté en inglés
public class EntornoInfoIdiomaTest {

    private final Locale idiomaDelSistema = Locale.getDefault();

    private EntornoInfo entorno(String url, String... perfiles) {
        MockEnvironment environment = new MockEnvironment();
        environment.setActiveProfiles(perfiles);
        return new EntornoInfo(environment, url, "1.4.0-SNAPSHOT");
    }

    @AfterEach
    public void restaura() {
        LocaleContextHolder.resetLocaleContext();
        Locale.setDefault(idiomaDelSistema);
    }

    @Test
    public void enUnaPeticionEnInglesLaBaseDeDatosSeDescribeEnIngles() {
        // GIVEN
        // Una petición en inglés
        LocaleContextHolder.setLocale(Locale.ENGLISH);

        // WHEN, THEN
        assertThat(entorno("jdbc:h2:mem:dev", "dev").getBaseDatos()).isEqualTo("In-memory H2 (dev)");
        assertThat(entorno("jdbc:postgresql://localhost:5432/mads").getBaseDatos())
                .isEqualTo("PostgreSQL (localhost:5432/mads)");
        assertThat(entorno("").getBaseDatos()).isEqualTo("unknown");
        assertThat(entorno("", "dev").getEtiqueta()).isEqualTo("dev · unknown");
    }

    @Test
    public void fueraDeUnaPeticionSaleEnEspanyolAunqueElSistemaEsteEnIngles() {
        // GIVEN
        // El sistema en inglés y ninguna petición en curso
        Locale.setDefault(Locale.US);
        LocaleContextHolder.resetLocaleContext();

        // WHEN, THEN
        assertThat(entorno("jdbc:h2:mem:dev", "dev").getBaseDatos()).isEqualTo("H2 en memoria (dev)");
        assertThat(entorno("").getBaseDatos()).isEqualTo("desconocida");
    }
}
