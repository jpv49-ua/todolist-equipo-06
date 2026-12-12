package madstodolist.github;

import madstodolist.config.Mensajes;
import madstodolist.dto.UsuarioData;
import madstodolist.oauth.GitHubOAuth;
import madstodolist.service.ExcepcionConCodigo;
import madstodolist.service.UsuarioService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.jdbc.Sql;

import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;
import static org.mockito.Mockito.when;

// Los errores al guardar el token de GitHub (TokensGitHubException) llevan el código de su mensaje,
// para mostrarlos en el idioma del usuario, y getMessage() sigue siendo el texto en español.
// Mismo contexto de Spring que TokensGitHubTest.
@SpringBootTest(properties = "app.clave-cifrado=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=")
@Sql(scripts = "/clean-db.sql")
public class TokensGitHubConCodigoTest {

    @Autowired
    TokensGitHub tokensGitHub;

    @Autowired
    UsuarioService usuarioService;

    @Autowired
    JdbcTemplate jdbc;

    @MockBean
    GitHubOAuth gitHubOAuth;

    @BeforeEach
    void configurado() {
        when(gitHubOAuth.isConfigurado()).thenReturn(true);
    }

    private Long addUsuario(String email, String githubLogin) {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail(email);
        usuario.setPassword("123");
        Long id = usuarioService.registrar(usuario).getId();
        if (githubLogin != null) {
            jdbc.update("UPDATE usuarios SET github_login = ? WHERE id = ?", githubLogin, id);
        }
        return id;
    }

    private static TokenGitHub token(String login) {
        return new TokenGitHub(login, "gho_" + login, null, null, null);
    }

    private static void compruebaCodigo(TokensGitHubException e, String codigo, String textoEspanyol,
                                        String textoIngles) {
        assertThat(e).isNotNull().isInstanceOf(ExcepcionConCodigo.class);
        ExcepcionConCodigo conCodigo = (ExcepcionConCodigo) (RuntimeException) e;
        assertThat(conCodigo.getCodigo()).isEqualTo(codigo);
        assertThat(e.getMessage()).isEqualTo(textoEspanyol);
        assertThat(Mensajes.enIdioma(Locale.ENGLISH, codigo, conCodigo.getArgumentos())).isEqualTo(textoIngles);
    }

    @Test
    public void losErroresAlGuardarElTokenLlevanCodigo() {
        // GIVEN
        // Ana está unida a la cuenta de GitHub ana-gh y Bea a ninguna
        Long ana = addUsuario("ana@ua", "ana-gh");
        Long bea = addUsuario("bea@ua", null);

        // WHEN, THEN
        // Bea autoriza la cuenta de Ana
        compruebaCodigo(catchThrowableOfType(() -> tokensGitHub.guarda(bea, token("ana-gh")),
                        TokensGitHubException.class),
                "github.error.cuentaDeOtro",
                "La cuenta de GitHub @ana-gh ya es de otro usuario",
                "The GitHub account @ana-gh already belongs to another user");
        // Ana autoriza otra cuenta distinta de la suya
        compruebaCodigo(catchThrowableOfType(() -> tokensGitHub.guarda(ana, token("otra-gh")),
                        TokensGitHubException.class),
                "github.error.otraCuenta",
                "Has autorizado la cuenta de GitHub @otra-gh, pero tu usuario está unido a @ana-gh. "
                        + "Entra en GitHub con esa cuenta y vuelve a vincular",
                "You authorized the GitHub account @otra-gh, but your user is linked to @ana-gh. "
                        + "Sign in to GitHub with that account and link it again");
        // un usuario que no existe
        compruebaCodigo(catchThrowableOfType(() -> tokensGitHub.guarda(12345L, token("eva-gh")),
                        TokensGitHubException.class),
                "github.error.usuarioNoExiste",
                "No existe el usuario 12345",
                "User 12345 does not exist");
    }
}
