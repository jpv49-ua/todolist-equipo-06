package madstodolist.oauth;

import madstodolist.config.Mensajes;
import madstodolist.service.ExcepcionConCodigo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;

import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

// Los errores del inicio de sesión con GitHub y Google (OAuthException) llevan el código de su
// mensaje, para mostrarlos en el idioma del usuario, y getMessage() sigue siendo el texto en español.
// GitHub y Google se simulan con MockRestServiceServer.
public class OAuthExcepcionesConCodigoTest {

    private RestTemplate restTemplate;
    private MockRestServiceServer servidor;
    private GitHubOAuth gitHub;
    private GoogleOAuth google;

    @BeforeEach
    public void simulaProveedores() {
        restTemplate = new RestTemplate();
        servidor = MockRestServiceServer.bindTo(restTemplate).build();
        gitHub = new GitHubOAuth(restTemplate, "id-github", "secreto-github");
        google = new GoogleOAuth(restTemplate, "id-google", "secreto-google");
    }

    private static void compruebaCodigo(OAuthException e, String codigo, String textoEspanyol, String textoIngles) {
        assertThat(e).isNotNull().isInstanceOf(ExcepcionConCodigo.class);
        ExcepcionConCodigo conCodigo = (ExcepcionConCodigo) (RuntimeException) e;
        assertThat(conCodigo.getCodigo()).isEqualTo(codigo);
        assertThat(e.getMessage()).isEqualTo(textoEspanyol);
        assertThat(Mensajes.enIdioma(Locale.ENGLISH, codigo, conCodigo.getArgumentos())).isEqualTo(textoIngles);
    }

    @Test
    public void googleSinEmailVerificadoLlevaCodigo() {
        // GIVEN
        // Google da el token, pero el email de la cuenta no está verificado
        servidor.expect(requestTo(GoogleOAuth.URL_TOKEN))
                .andRespond(withSuccess("{\"access_token\":\"token-google\"}", MediaType.APPLICATION_JSON));
        servidor.expect(requestTo(GoogleOAuth.URL_USERINFO))
                .andRespond(withSuccess("{\"sub\":\"1\",\"email\":\"ana@gmail.com\",\"email_verified\":false}",
                        MediaType.APPLICATION_JSON));

        // WHEN
        OAuthException e = catchThrowableOfType(() -> google.obtenCuenta("codigo", "https://app/callback"),
                OAuthException.class);

        // THEN
        // lleva su código, el texto en español de siempre y su texto en inglés
        compruebaCodigo(e, "oauth.error.sinEmailGoogle",
                "Tu cuenta de Google no tiene un email verificado",
                "Your Google account has no verified email");
    }

    @Test
    public void googleSinTokenLlevaCodigo() {
        // GIVEN
        // Google no da el token
        servidor.expect(requestTo(GoogleOAuth.URL_TOKEN))
                .andRespond(withSuccess("{\"error\":\"invalid_grant\"}", MediaType.APPLICATION_JSON));

        // WHEN
        OAuthException e = catchThrowableOfType(() -> google.obtenCuenta("codigo", "https://app/callback"),
                OAuthException.class);

        // THEN
        compruebaCodigo(e, "oauth.error.loginRechazadoGoogle",
                "Google no ha aceptado el inicio de sesión",
                "Google did not accept the sign-in");
    }

    @Test
    public void gitHubRechazaElCodigoYElErrorDeGitHubVaComoArgumento() {
        // GIVEN
        // GitHub rechaza el código (caducado o ya usado)
        servidor.expect(requestTo(GitHubOAuth.URL_TOKEN))
                .andRespond(withSuccess("{\"error\":\"bad_verification_code\"}", MediaType.APPLICATION_JSON));

        // WHEN
        OAuthException e = catchThrowableOfType(() -> gitHub.obtenCuenta("codigo", "https://app/callback"),
                OAuthException.class);

        // THEN
        // el error de GitHub no se traduce: va tal cual entre paréntesis
        compruebaCodigo(e, "oauth.error.loginRechazadoGitHub",
                "GitHub no ha aceptado el inicio de sesión (bad_verification_code)",
                "GitHub did not accept the sign-in (bad_verification_code)");
    }

    @Test
    public void gitHubSinEmailPrincipalVerificadoLlevaCodigo() {
        // GIVEN
        // La cuenta de GitHub solo tiene un email sin verificar
        servidor.expect(requestTo(GitHubOAuth.URL_TOKEN))
                .andRespond(withSuccess("{\"access_token\":\"token-github\"}", MediaType.APPLICATION_JSON));
        servidor.expect(requestTo(GitHubOAuth.URL_API + "/user"))
                .andRespond(withSuccess("{\"login\":\"ana-gh\"}", MediaType.APPLICATION_JSON));
        servidor.expect(requestTo(GitHubOAuth.URL_API + "/user/emails"))
                .andRespond(withSuccess("[{\"email\":\"ana@ua.es\",\"primary\":true,\"verified\":false}]",
                        MediaType.APPLICATION_JSON));

        // WHEN
        OAuthException e = catchThrowableOfType(() -> gitHub.obtenCuenta("codigo", "https://app/callback"),
                OAuthException.class);

        // THEN
        compruebaCodigo(e, "oauth.error.sinEmailGitHub",
                "Tu cuenta de GitHub no tiene un email principal verificado",
                "Your GitHub account has no verified primary email");
    }

    @Test
    public void laVinculacionSinTokenNiErrorDiceSinToken() {
        // GIVEN
        // GitHub responde a la vinculación sin token y sin decir el error
        servidor.expect(requestTo(GitHubOAuth.URL_TOKEN))
                .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

        // WHEN
        OAuthException e = catchThrowableOfType(() -> gitHub.obtenTokenVinculacion("codigo", "https://app/callback"),
                OAuthException.class);

        // THEN
        // «sin token» también se traduce
        compruebaCodigo(e, "oauth.error.vinculacionRechazada.sinToken",
                "GitHub no ha aceptado la vinculación (sin token)",
                "GitHub did not accept the link (no token)");
    }

    @Test
    public void sinConexionConGitHubLlevaCodigoYConservaLaCausa() {
        // GIVEN
        // GitHub falla al pedir el token
        servidor.expect(requestTo(GitHubOAuth.URL_TOKEN)).andRespond(withServerError());

        // WHEN
        OAuthException e = catchThrowableOfType(() -> gitHub.obtenTokenVinculacion("codigo", "https://app/callback"),
                OAuthException.class);

        // THEN
        compruebaCodigo(e, "oauth.error.noConecta",
                "No se ha podido conectar con GitHub. Inténtalo de nuevo",
                "Could not connect to GitHub. Please try again");
        assertThat(e.getCause()).isNotNull();
    }
}
