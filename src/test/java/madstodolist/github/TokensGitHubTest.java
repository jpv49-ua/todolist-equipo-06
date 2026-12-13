package madstodolist.github;

import madstodolist.dto.UsuarioData;
import madstodolist.oauth.GitHubOAuth;
import madstodolist.oauth.OAuthException;
import madstodolist.service.UsuarioService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.jdbc.Sql;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

// Tokens de GitHub de cada usuario para sincronizar: se guardan cifrados y se renuevan solos
@SpringBootTest(properties = "app.clave-cifrado=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=")
@Sql(scripts = "/clean-db.sql")
public class TokensGitHubTest {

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

    private static TokenGitHub token(String login, String acceso, LocalDateTime caduca, LocalDateTime refreshCaduca) {
        return new TokenGitHub(login, acceso, "ghr_" + acceso, caduca, refreshCaduca);
    }

    @Test
    public void guardaElTokenCifradoYLoDevuelve() {
        Long ana = addUsuario("ana@ua", "ana-gh");
        LocalDateTime dentroDeOchoHoras = LocalDateTime.now().plusHours(8);

        tokensGitHub.guarda(ana, token("ana-gh", "gho_1", dentroDeOchoHoras, LocalDateTime.now().plusMonths(6)));

        assertThat(tokensGitHub.estaActivo()).isTrue();
        assertThat(tokensGitHub.estaVinculado(ana)).isTrue();
        assertThat(tokensGitHub.token(ana)).contains("gho_1");
        String enLaBd = jdbc.queryForObject("SELECT github_token FROM usuarios WHERE id = ?", String.class, ana);
        assertThat(enLaBd).isNotBlank().doesNotContain("gho_1");
    }

    @Test
    public void soloSeAceptaLaCuentaDeGitHubDelUsuario() {
        Long ana = addUsuario("ana@ua", "ana-gh");
        Long sinGitHub = addUsuario("luis@ua", null);
        LocalDateTime luego = LocalDateTime.now().plusHours(8);

        // Otra cuenta de GitHub que no es la suya
        assertThatThrownBy(() -> tokensGitHub.guarda(ana, token("otra", "gho_1", luego, null)))
                .isInstanceOf(TokensGitHubException.class).hasMessageContaining("@ana-gh");
        assertThat(tokensGitHub.estaVinculado(ana)).isFalse();

        // Sin cuenta de GitHub: se le asigna, salvo que sea de otro usuario
        assertThatThrownBy(() -> tokensGitHub.guarda(sinGitHub, token("ANA-GH", "gho_2", luego, null)))
                .isInstanceOf(TokensGitHubException.class);
        tokensGitHub.guarda(sinGitHub, token("luis-gh", "gho_2", luego, null));
        assertThat(usuarioService.findById(sinGitHub).getGithubLogin()).isEqualTo("luis-gh");
        assertThat(tokensGitHub.token(sinGitHub)).contains("gho_2");
    }

    @Test
    public void unTokenCaducadoSeRenuevaConElRefreshToken() {
        Long ana = addUsuario("ana@ua", "ana-gh");
        tokensGitHub.guarda(ana, token("ana-gh", "gho_viejo", LocalDateTime.now().minusMinutes(1),
                LocalDateTime.now().plusMonths(6)));
        when(gitHubOAuth.renuevaToken("ghr_gho_viejo")).thenReturn(token("ana-gh", "gho_nuevo",
                LocalDateTime.now().plusHours(8), LocalDateTime.now().plusMonths(6)));

        assertThat(tokensGitHub.token(ana)).contains("gho_nuevo");
        // Ya renovado: la siguiente vez no se vuelve a pedir
        assertThat(tokensGitHub.token(ana)).contains("gho_nuevo");
        verify(gitHubOAuth, times(1)).renuevaToken(anyString());
    }

    @Test
    public void siNoSePuedeRenovarSeDesvincula() {
        Long ana = addUsuario("ana@ua", "ana-gh");
        Long luis = addUsuario("luis@ua", "luis-gh");
        LocalDateTime caducado = LocalDateTime.now().minusMinutes(1);
        tokensGitHub.guarda(ana, token("ana-gh", "gho_1", caducado, LocalDateTime.now().minusDays(1)));
        tokensGitHub.guarda(luis, token("luis-gh", "gho_2", caducado, LocalDateTime.now().plusMonths(6)));
        when(gitHubOAuth.renuevaToken(anyString())).thenThrow(new OAuthException("bad_refresh_token"));

        // El refresh token de Ana también ha caducado: ni se intenta
        assertThat(tokensGitHub.estaVinculado(ana)).isFalse();
        assertThat(tokensGitHub.token(ana)).isEmpty();
        // El de Luis lo rechaza GitHub (revocado): se borra
        assertThat(tokensGitHub.token(luis)).isEmpty();
        assertThat(tokensGitHub.estaVinculado(luis)).isFalse();
        verify(gitHubOAuth, times(1)).renuevaToken("ghr_gho_2");
    }

    @Test
    public void unTokenQueNoCaducaSirveSiempreYSePuedeBorrar() {
        Long ana = addUsuario("ana@ua", "ana-gh");
        tokensGitHub.guarda(ana, token("ana-gh", "gho_1", null, null));

        assertThat(tokensGitHub.token(ana)).contains("gho_1");

        tokensGitHub.borra(ana);
        assertThat(tokensGitHub.estaVinculado(ana)).isFalse();
        assertThat(tokensGitHub.token(ana)).isEmpty();
        // El usuario de GitHub se queda (sigue sirviendo para entrar)
        assertThat(usuarioService.findById(ana).getGithubLogin()).isEqualTo("ana-gh");
    }
}
