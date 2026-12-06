package madstodolist.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

// Sin client id ni secret (como en local) no se puede entrar con GitHub ni con Google
// y el login queda como siempre. Las propiedades vacías ganan a las variables de entorno,
// así el test no depende de si quien lo ejecuta tiene definidas GITHUB_CLIENT_ID, etc.
@SpringBootTest(properties = {
        "oauth.github.client-id=", "oauth.github.client-secret=",
        "oauth.google.client-id=", "oauth.google.client-secret="
})
@AutoConfigureMockMvc
public class OAuthDesactivadoWebTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    public void elLoginNoMuestraLosBotones() throws Exception {
        mockMvc.perform(get("/login"))
                .andExpect(status().isOk())
                .andExpect(content().string(allOf(
                        containsString("Login"), not(containsString("Entrar con")), not(containsString("/login/github")))));
    }

    @Test
    public void lasRutasDeGitHubYGoogleNoExisten() throws Exception {
        mockMvc.perform(get("/login/github")).andExpect(status().isNotFound());
        mockMvc.perform(get("/login/google/callback").param("code", "x").param("state", "y"))
                .andExpect(status().isNotFound());
    }
}
