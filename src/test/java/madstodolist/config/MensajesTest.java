package madstodolist.config;

import madstodolist.service.ExcepcionConCodigo;
import madstodolist.service.UsuarioServiceException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.context.support.ResourceBundleMessageSource;

import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

// Componente Mensajes: textos de los controladores en el idioma de la petición
public class MensajesTest {

    private static Mensajes mensajes() {
        ResourceBundleMessageSource fuente = new ResourceBundleMessageSource();
        fuente.setBasename("messages");
        fuente.setDefaultEncoding("UTF-8");
        fuente.setFallbackToSystemLocale(false);
        return new Mensajes(fuente);
    }

    @AfterEach
    public void limpiaIdioma() {
        LocaleContextHolder.resetLocaleContext();
    }

    @Test
    public void daElTextoEnElIdiomaActualConSusArgumentos() {
        // GIVEN
        // La petición en inglés
        LocaleContextHolder.setLocale(Locale.ENGLISH);

        // WHEN, THEN
        // el texto sale en inglés, con el argumento
        assertThat(mensajes().texto("usuario.error.emailRegistrado", "ana@ua"))
                .isEqualTo("The email ana@ua is already registered");
    }

    @Test
    public void enEspanyolDaElTextoDeMessagesProperties() {
        // GIVEN
        // La petición en español
        LocaleContextHolder.setLocale(new Locale("es"));

        // WHEN, THEN
        assertThat(mensajes().texto("usuario.error.emailRegistrado", "ana@ua"))
                .isEqualTo("El email ana@ua ya está registrado");
    }

    @Test
    public void traduceUnaExcepcionConCodigoYSinCodigoDaSuMensaje() {
        // GIVEN
        // La petición en inglés
        LocaleContextHolder.setLocale(Locale.ENGLISH);

        // WHEN, THEN
        // una excepción con código sale traducida y una sin código, con su mensaje
        assertThat(mensajes().error(new UsuarioServiceException("usuario.error.emailVacio", ExcepcionConCodigo.args())))
                .isEqualTo("The email cannot be empty");
        assertThat(mensajes().error(new UsuarioServiceException("Sin traducir")))
                .isEqualTo("Sin traducir");
    }
}
