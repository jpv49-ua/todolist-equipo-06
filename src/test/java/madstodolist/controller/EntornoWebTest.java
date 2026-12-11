package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.config.EntornoInfo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;

// Etiqueta con el perfil y la base de datos en el menú, el login y el registro,
// y versión de la aplicación (la del pom.xml) en el login y en Acerca de.
// Se moquea EntornoInfo para simular los distintos perfiles.
@SpringBootTest
@AutoConfigureMockMvc
public class EntornoWebTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private ManagerUserSession managerUserSession;

    @MockBean
    private EntornoInfo entornoInfo;

    @BeforeEach
    public void ningunUsuarioLogeado() {
        when(managerUserSession.usuarioLogeado()).thenReturn(null);
    }

    private void simularPerfil(String perfil, String baseDatos, String etiqueta, boolean produccion) {
        when(entornoInfo.getPerfil()).thenReturn(perfil);
        when(entornoInfo.getBaseDatos()).thenReturn(baseDatos);
        when(entornoInfo.getEtiqueta()).thenReturn(etiqueta);
        when(entornoInfo.isProduccion()).thenReturn(produccion);
    }

    @Test
    public void fueraDeProduccionLaEtiquetaApareceEnMenuLoginYRegistro() throws Exception {
        simularPerfil("postgres", "PostgreSQL (localhost:5432/mads)", "postgres · PostgreSQL", false);

        for (String url : new String[]{"/about", "/login", "/registro"}) {
            this.mockMvc.perform(get(url))
                    .andExpect(content().string(allOf(
                            containsString("class=\"etiqueta-entorno"),
                            containsString(">postgres · PostgreSQL<"),
                            containsString("title=\"Perfil: postgres · Base de datos: PostgreSQL (localhost:5432/mads)\"")
                    )));
        }
    }

    @Test
    public void enProduccionNoHayEtiquetaPeroAcercaDeMuestraElPerfil() throws Exception {
        simularPerfil("postgres-prod", "PostgreSQL (postgres-prod:5432/mads)", "postgres-prod · PostgreSQL", true);

        for (String url : new String[]{"/about", "/login", "/registro"}) {
            this.mockMvc.perform(get(url))
                    .andExpect(content().string(not(containsString("etiqueta-entorno"))));
        }
        this.mockMvc.perform(get("/about"))
                .andExpect(content().string(allOf(
                        containsString("Perfil: postgres-prod"),
                        containsString("Base de datos: PostgreSQL (postgres-prod:5432/mads)")
                )));
    }

    @Test
    public void elLoginYAcercaDeMuestranLaVersionDelPom() throws Exception {
        simularPerfil("postgres-prod", "PostgreSQL (postgres-prod:5432/mads)", "postgres-prod · PostgreSQL", true);
        when(entornoInfo.getVersion()).thenReturn("9.8.7");

        // Aunque en producción no sale la etiqueta del entorno, la versión sí
        for (String url : new String[]{"/login", "/about"}) {
            this.mockMvc.perform(get(url))
                    .andExpect(content().string(containsString("Versión 9.8.7")));
        }
    }
}
