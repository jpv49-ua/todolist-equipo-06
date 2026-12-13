package madstodolist.service;

import madstodolist.dto.UsuarioData;
import madstodolist.service.UsuarioService.LoginStatus;
import madstodolist.service.UsuarioService.ProveedorLogin;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.jdbc.Sql;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

// Inicio de sesión con GitHub y Google en UsuarioService (loginExterno) y usuarios sin contraseña
@SpringBootTest
@Sql(scripts = "/clean-db.sql")
public class LoginExternoServiceTest {

    @Autowired
    private UsuarioService usuarioService;

    private UsuarioData registraUsuario(String email, String password) {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail(email);
        usuario.setNombre("Ana García");
        usuario.setPassword(password);
        return usuarioService.registrar(usuario);
    }

    @Test
    public void entrarConGitHubPorPrimeraVezCreaUnUsuarioSinPassword() {
        // WHEN
        UsuarioData usuario = usuarioService.loginExterno(ProveedorLogin.GITHUB, "anagarcia", "ana@gmail.com", "Ana García");

        // THEN
        assertThat(usuario.getId()).isNotNull();
        assertThat(usuario.getEmail()).isEqualTo("ana@gmail.com");
        assertThat(usuario.getNombre()).isEqualTo("Ana García");
        assertThat(usuario.getGithubLogin()).isEqualTo("anagarcia");
        assertThat(usuario.isTienePassword()).isFalse();
        assertThat(usuario.isAdmin()).isFalse();
        assertThat(usuarioService.findByEmail("ana@gmail.com").getId()).isEqualTo(usuario.getId());
    }

    @Test
    public void sinNombreEnGitHubSeUsaElUsuarioDeGitHub() {
        UsuarioData usuario = usuarioService.loginExterno(ProveedorLogin.GITHUB, "anagarcia", "ana@gmail.com", null);

        assertThat(usuario.getNombre()).isEqualTo("anagarcia");
    }

    @Test
    public void entrarConGitHubOtraVezDevuelveElMismoUsuarioAunqueCambieElEmail() {
        // GIVEN
        Long id = usuarioService.loginExterno(ProveedorLogin.GITHUB, "anagarcia", "ana@gmail.com", "Ana").getId();

        // WHEN: el usuario de GitHub no distingue mayúsculas y su email principal ha cambiado
        UsuarioData usuario = usuarioService.loginExterno(ProveedorLogin.GITHUB, "AnaGarcia", "ana@ua.es", "Ana");

        // THEN
        assertThat(usuario.getId()).isEqualTo(id);
        assertThat(usuario.getEmail()).isEqualTo("ana@gmail.com");
    }

    @Test
    public void entrarConGitHubConElEmailDeUnUsuarioExistenteLoVincula() {
        // GIVEN: un usuario registrado con contraseña
        Long id = registraUsuario("ana@gmail.com", "12345678").getId();

        // WHEN
        UsuarioData usuario = usuarioService.loginExterno(ProveedorLogin.GITHUB, "anagarcia", "ana@gmail.com", "Otro nombre");

        // THEN: es el mismo usuario, conserva su contraseña y su nombre, y queda vinculado
        assertThat(usuario.getId()).isEqualTo(id);
        assertThat(usuario.getNombre()).isEqualTo("Ana García");
        assertThat(usuarioService.findById(id).getGithubLogin()).isEqualTo("anagarcia");
        assertThat(usuarioService.login("ana@gmail.com", "12345678")).isEqualTo(LoginStatus.LOGIN_OK);
    }

    @Test
    public void noSeVinculaUnEmailQueYaTieneOtraCuentaDeGitHub() {
        // GIVEN
        usuarioService.loginExterno(ProveedorLogin.GITHUB, "anagarcia", "ana@gmail.com", "Ana");

        // WHEN, THEN: otra cuenta de GitHub con el mismo email
        assertThatThrownBy(() -> usuarioService.loginExterno(ProveedorLogin.GITHUB, "otra-ana", "ana@gmail.com", "Ana"))
                .isInstanceOf(UsuarioServiceException.class)
                .hasMessageContaining("@anagarcia");
    }

    @Test
    public void entrarConGoogleUsaElEmail() {
        // GIVEN
        Long id = registraUsuario("ana@gmail.com", "12345678").getId();

        // WHEN
        UsuarioData existente = usuarioService.loginExterno(ProveedorLogin.GOOGLE, null, "ana@gmail.com", "Ana");
        UsuarioData nuevo = usuarioService.loginExterno(ProveedorLogin.GOOGLE, null, "luis@gmail.com", "Luis Pérez");

        // THEN
        assertThat(existente.getId()).isEqualTo(id);
        assertThat(existente.getGithubLogin()).isNull();
        assertThat(nuevo.getId()).isNotEqualTo(id);
        assertThat(nuevo.getNombre()).isEqualTo("Luis Pérez");
        assertThat(nuevo.isTienePassword()).isFalse();
    }

    @Test
    public void sinEmailNoSePuedeEntrar() {
        assertThatThrownBy(() -> usuarioService.loginExterno(ProveedorLogin.GOOGLE, null, null, "Ana"))
                .isInstanceOf(UsuarioServiceException.class);
        assertThatThrownBy(() -> usuarioService.loginExterno(ProveedorLogin.GITHUB, null, "ana@gmail.com", "Ana"))
                .isInstanceOf(UsuarioServiceException.class);
    }

    @Test
    public void loginConPasswordDeUnUsuarioSinPassword() {
        // GIVEN
        usuarioService.loginExterno(ProveedorLogin.GITHUB, "anagarcia", "ana@gmail.com", "Ana");

        // WHEN, THEN
        assertThat(usuarioService.login("ana@gmail.com", "")).isEqualTo(LoginStatus.SIN_PASSWORD);
        assertThat(usuarioService.login("ana@gmail.com", null)).isEqualTo(LoginStatus.SIN_PASSWORD);
    }

    @Test
    public void unUsuarioSinPasswordPuedeCrearUnaSinIndicarLaActual() {
        // GIVEN
        Long id = usuarioService.loginExterno(ProveedorLogin.GITHUB, "anagarcia", "ana@gmail.com", "Ana").getId();

        // WHEN
        usuarioService.cambiaPassword(id, null, "nueva1234");

        // THEN: ya puede entrar con su correo, y para cambiarla otra vez necesita la actual
        assertThat(usuarioService.login("ana@gmail.com", "nueva1234")).isEqualTo(LoginStatus.LOGIN_OK);
        assertThatThrownBy(() -> usuarioService.cambiaPassword(id, null, "otra5678"))
                .isInstanceOf(UsuarioServiceException.class);
    }
}
