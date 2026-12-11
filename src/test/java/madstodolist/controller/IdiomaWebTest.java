package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.dto.UsuarioData;
import madstodolist.service.UsuarioService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.web.servlet.MockMvc;

import javax.servlet.http.Cookie;

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.cookie;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@Sql(scripts = "/clean-db.sql")
public class IdiomaWebTest {

    // Enlace del selector a un idioma marcado como el activo
    private static final String ES_ACTIVO = "(?s).*<a[^>]*href=\"/idioma/es\"[^>]*aria-current=\"true\".*";
    private static final String EN_ACTIVO = "(?s).*<a[^>]*href=\"/idioma/en\"[^>]*aria-current=\"true\".*";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioService usuarioService;

    @MockBean
    private ManagerUserSession managerUserSession;

    private Long addUsuarioBD() {
        UsuarioData usuario = new UsuarioData();
        usuario.setEmail("ana.garcia@gmail.com");
        usuario.setNombre("Ana García");
        usuario.setPassword("12345678");
        return usuarioService.registrar(usuario).getId();
    }

    @Test
    public void sinCookieLaAppSaleEnEspanyol() throws Exception {
        // GIVEN
        // Ningún usuario logeado y sin la cookie del idioma

        // WHEN, THEN
        // la página sale en español
        this.mockMvc.perform(get("/login"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("<html lang=\"es\">")))
                .andExpect(content().string(matchesPattern(ES_ACTIVO)));
    }

    @Test
    public void conLaCookieEnLaAppSaleEnIngles() throws Exception {
        // GIVEN
        // La cookie del idioma en inglés

        // WHEN, THEN
        // la página sale en inglés y el selector marca EN como activo
        this.mockMvc.perform(get("/login").cookie(new Cookie("idioma", "en")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("<html lang=\"en\">")))
                .andExpect(content().string(matchesPattern(EN_ACTIVO)))
                .andExpect(content().string(not(matchesPattern(ES_ACTIVO))));
    }

    @Test
    public void conUnaCookieDeOtroIdiomaSaleEnEspanyol() throws Exception {
        // GIVEN
        // Una cookie con un valor que no es un idioma válido

        // WHEN, THEN
        // la página sale en español
        this.mockMvc.perform(get("/login").cookie(new Cookie("idioma", "no vale")))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("<html lang=\"es\">")));
    }

    @Test
    public void cambiarIdiomaGuardaLaCookieYVuelveALaPaginaAnterior() throws Exception {
        // GIVEN
        // Un usuario que está en el login con la query ?x=1

        // WHEN
        // pulsa EN
        this.mockMvc.perform(get("/idioma/en").header("Referer", "http://localhost/login?x=1"))
                // THEN
                // se guarda la cookie del idioma durante un año y vuelve a la página en la que estaba
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?x=1"))
                .andExpect(cookie().value("idioma", "en"))
                .andExpect(cookie().maxAge("idioma", 365 * 24 * 60 * 60));
    }

    @Test
    public void cambiarIdiomaConUnRefererDeOtraWebVaAlInicio() throws Exception {
        // GIVEN
        // Un enlace a /idioma/en desde otra web

        // WHEN, THEN
        // cambia el idioma pero no redirige a la otra web, sino al inicio
        this.mockMvc.perform(get("/idioma/en").header("Referer", "https://otra-web.com/login"))
                .andExpect(redirectedUrl("/"))
                .andExpect(cookie().value("idioma", "en"));
        this.mockMvc.perform(get("/idioma/en").header("Referer", "//otra-web.com/login"))
                .andExpect(redirectedUrl("/"));
    }

    @Test
    public void cambiarIdiomaSinRefererVaAlInicio() throws Exception {
        // WHEN, THEN
        // sin Referer (o uno mal formado) vuelve al inicio
        this.mockMvc.perform(get("/idioma/es"))
                .andExpect(redirectedUrl("/"))
                .andExpect(cookie().value("idioma", "es"));
        this.mockMvc.perform(get("/idioma/es").header("Referer", "http://localhost/ ^mal"))
                .andExpect(redirectedUrl("/"));
    }

    @Test
    public void cambiarIdiomaConUnCodigoNoValidoNoCambiaNada() throws Exception {
        // GIVEN
        // Un usuario en el login con la app en inglés

        // WHEN
        // pide un idioma que no existe
        this.mockMvc.perform(get("/idioma/fr").cookie(new Cookie("idioma", "en"))
                        .header("Referer", "http://localhost/login"))
                // THEN
                // no se toca la cookie y vuelve a la página en la que estaba
                .andExpect(redirectedUrl("/login"))
                .andExpect(cookie().doesNotExist("idioma"));
    }

    @Test
    public void elSelectorSaleEnElLoginYEnElRegistro() throws Exception {
        // WHEN, THEN
        // el login y el registro tienen el selector ES · EN, cada enlace con su idioma y su título
        for (String pagina : new String[]{"/login", "/registro"}) {
            this.mockMvc.perform(get(pagina))
                    .andExpect(content().string(allOf(
                            containsString("class=\"selector-idioma"),
                            containsString("href=\"/idioma/es\" lang=\"es\" hreflang=\"es\" title=\"Español\""),
                            containsString("href=\"/idioma/en\" lang=\"en\" hreflang=\"en\" title=\"English\""))))
                    .andExpect(content().string(matchesPattern(ES_ACTIVO)));
        }
    }

    @Test
    public void elSelectorSaleEnElMenuSinUsuarioLogeado() throws Exception {
        // GIVEN
        // Ningún usuario logeado
        when(managerUserSession.usuarioLogeado()).thenReturn(null);

        // WHEN, THEN
        // el menú de la página acerca de tiene el selector con EN activo
        this.mockMvc.perform(get("/about").cookie(new Cookie("idioma", "en")))
                .andExpect(content().string(containsString("class=\"selector-idioma")))
                .andExpect(content().string(matchesPattern(EN_ACTIVO)));
    }

    @Test
    public void elSelectorSaleEnElMenuDeUnUsuarioLogeado() throws Exception {
        // GIVEN
        // Un usuario logeado
        when(managerUserSession.usuarioLogeado()).thenReturn(addUsuarioBD());

        // WHEN, THEN
        // el menú tiene el selector, con ES activo
        this.mockMvc.perform(get("/about"))
                .andExpect(content().string(allOf(
                        containsString("<html lang=\"es\">"),
                        containsString("class=\"selector-idioma"))))
                .andExpect(content().string(matchesPattern(ES_ACTIVO)));
    }
}
