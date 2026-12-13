package madstodolist.service;

import org.junit.jupiter.api.Test;

import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;

// Excepciones de los servicios con código de mensaje: el controlador las traduce con el código,
// pero getMessage() sigue dando el texto en español de messages.properties
public class ExcepcionesConCodigoTest {

    @Test
    public void unaExcepcionConCodigoDaSuTextoEnEspanyol() {
        // WHEN
        // se crea una excepción con código y argumentos
        UsuarioServiceException e = new UsuarioServiceException("usuario.error.emailRegistrado",
                ExcepcionConCodigo.args("ana@ua"));

        // THEN
        // getMessage() es el texto en español, con los argumentos, y se conservan el código y los argumentos
        assertThat(e.getMessage()).isEqualTo("El email ana@ua ya está registrado");
        assertThat(e.getCodigo()).isEqualTo("usuario.error.emailRegistrado");
        assertThat(e.getArgumentos()).containsExactly("ana@ua");
    }

    @Test
    public void losNumerosNoSeFormateanConSeparadorDeMiles() {
        // WHEN
        // se crea una excepción con un id grande como argumento
        UsuarioServiceException e = new UsuarioServiceException("usuario.error.noExiste",
                ExcepcionConCodigo.args(12345L));

        // THEN
        // el id sale tal cual, como con la concatenación de antes
        assertThat(e.getMessage()).isEqualTo("No existe usuario con id 12345");
    }

    @Test
    public void unaExcepcionSinCodigoSoloTieneSuMensaje() {
        // WHEN
        // se crea una excepción con un mensaje, como hasta ahora
        TareaServiceException e = new TareaServiceException("Un mensaje");

        // THEN
        // no tiene código
        assertThat(e.getMessage()).isEqualTo("Un mensaje");
        assertThat(e.getCodigo()).isNull();
    }

    @Test
    public void lasTresExcepcionesAdmitenCodigo() {
        // WHEN, THEN
        // las excepciones de tareas y categorías también se crean con código
        assertThat(new TareaServiceException("usuario.error.emailVacio", ExcepcionConCodigo.args()).getCodigo())
                .isEqualTo("usuario.error.emailVacio");
        assertThat(new CategoriaServiceException("usuario.error.emailVacio", ExcepcionConCodigo.args()).getMessage())
                .isEqualTo("El email no puede estar vacío");
    }

    @Test
    public void conElSistemaEnInglesGetMessageSigueEnEspanyol() {
        // GIVEN
        // Un servidor con el sistema en inglés
        Locale anterior = Locale.getDefault();
        try {
            Locale.setDefault(Locale.ENGLISH);

            // WHEN
            // se crean excepciones con código, con y sin argumentos
            UsuarioServiceException sinArgumentos = new UsuarioServiceException("usuario.error.passwordActual",
                    ExcepcionConCodigo.args());
            UsuarioServiceException conArgumentos = new UsuarioServiceException("usuario.error.emailRegistrado",
                    ExcepcionConCodigo.args("ana@ua"));

            // THEN
            // getMessage() sigue en español (messages.properties), no en el inglés de messages_en.properties
            assertThat(sinArgumentos.getMessage()).isEqualTo("La contraseña actual no es correcta");
            assertThat(conArgumentos.getMessage()).isEqualTo("El email ana@ua ya está registrado");
        } finally {
            Locale.setDefault(anterior);
        }
    }
}
