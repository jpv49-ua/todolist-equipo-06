package madstodolist.github;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.client.ExpectedCount.once;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

// Tableros de GitHub Projects con la API GraphQL de GitHub (simulada con MockRestServiceServer)
@SpringBootTest
public class GitHubApiGraphQLTest {

    static final String GRAPHQL = "https://api.github.com/graphql";

    @Autowired
    GitHubApi api;

    @Autowired
    @Qualifier("restTemplateOAuth")
    RestTemplate restTemplate;

    MockRestServiceServer servidor;

    @BeforeEach
    void preparar() {
        servidor = MockRestServiceServer.bindTo(restTemplate).build();
    }

    private static String json(String texto) {
        return texto.replace('\'', '"');
    }

    @Test
    public void leeLosCamposDeUnTableroDeUsuarioODeOrganizacion() {
        String respuesta = json("{'data':{'%s':{'projectV2':{'id':'P1','title':'Tablero','url':'https://github.com/users/d/projects/9',"
                + "'fields':{'nodes':[{'id':'ESTADO','name':'Status','dataType':'SINGLE_SELECT','options':[{'id':'o1','name':'Todo'},"
                + "{'id':'o2','name':'Done'}]},{'id':'INICIO','name':'Start date','dataType':'DATE'},"
                + "{'id':'T','name':'Title','dataType':'TITLE'}]}}}}}");
        servidor.expect(once(), requestTo(GRAPHQL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(jsonPath("$.query", containsString("user(login")))
                .andExpect(jsonPath("$.variables.login").value("d"))
                .andExpect(jsonPath("$.variables.numero").value(9))
                .andRespond(withSuccess(String.format(respuesta, "user"), MediaType.APPLICATION_JSON));
        servidor.expect(once(), requestTo(GRAPHQL))
                .andExpect(jsonPath("$.query", containsString("organization(login")))
                .andExpect(jsonPath("$.variables.login").value("una-org"))
                .andRespond(withSuccess(String.format(respuesta, "organization"), MediaType.APPLICATION_JSON));

        ProyectoGitHub proyecto = api.proyecto("tok", "https://github.com/users/d/projects/9");
        api.proyecto("tok", "https://github.com/orgs/una-org/projects/3/views/1");

        servidor.verify();
        assertThat(proyecto.getId()).isEqualTo("P1");
        assertThat(proyecto.getCampos()).extracting("id").containsExactly("ESTADO", "INICIO");
        CampoGitHub estado = proyecto.getCampos().get(0);
        assertThat(estado.isSeleccion()).isTrue();
        assertThat(estado.getOpciones()).containsEntry("Todo", "o1").containsEntry("Done", "o2");
        assertThat(proyecto.getCampos().get(1).isFecha()).isTrue();
    }

    @Test
    public void unErrorDeGraphQLOUnaUrlQueNoEsDeUnTableroDanError() {
        servidor.expect(once(), requestTo(GRAPHQL))
                .andRespond(withSuccess(json("{'data':{'user':null},'errors':[{'message':'Could not resolve to a User'}]}"),
                        MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> api.proyecto("tok", "https://github.com/users/nadie/projects/1"))
                .isInstanceOf(GitHubApiException.class).hasMessageContaining("Could not resolve");
        assertThatThrownBy(() -> api.proyecto("tok", "https://github.com/d/r"))
                .isInstanceOf(GitHubApiException.class);
    }

    @Test
    public void leeLasTarjetasConSusCampos() {
        servidor.expect(once(), requestTo(GRAPHQL))
                .andExpect(jsonPath("$.variables.proyecto").value("P1"))
                .andRespond(withSuccess(json("{'data':{'node':{'items':{'pageInfo':{'hasNextPage':true,'endCursor':'C1'},"
                        + "'nodes':[{'id':'I1','updatedAt':'2026-03-02T11:00:00Z','content':{'number':5,'repository':{'nameWithOwner':'d/r'}},"
                        + "'fieldValues':{'nodes':[{'optionId':'o2','field':{'id':'ESTADO'}},{'date':'2026-12-01','field':{'id':'INICIO'}},{}]}},"
                        + "{'id':'BORRADOR','updatedAt':'2026-03-02T11:00:00Z','content':{},'fieldValues':{'nodes':[]}}]}}}}"),
                        MediaType.APPLICATION_JSON));
        servidor.expect(once(), requestTo(GRAPHQL))
                .andExpect(jsonPath("$.variables.despues").value("C1"))
                .andRespond(withSuccess(json("{'data':{'node':{'items':{'pageInfo':{'hasNextPage':false,'endCursor':null},"
                        + "'nodes':[{'id':'I2','updatedAt':'2026-03-02T11:00:00Z','content':{'number':6,'repository':{'nameWithOwner':'d/r'}},"
                        + "'fieldValues':{'nodes':[]}}]}}}}"), MediaType.APPLICATION_JSON));

        List<TarjetaGitHub> tarjetas = api.tarjetas("tok", "P1");

        servidor.verify();
        assertThat(tarjetas).extracting("itemId").containsExactly("I1", "I2");
        assertThat(tarjetas.get(0).getRepo()).isEqualTo("d/r");
        assertThat(tarjetas.get(0).getNumero()).isEqualTo(5);
        assertThat(tarjetas.get(0).getOpcion("ESTADO")).isEqualTo("o2");
        assertThat(tarjetas.get(0).getFecha("INICIO")).isEqualTo(LocalDate.of(2026, 12, 1));
        assertThat(tarjetas.get(0).getActualizadaEn()).isNotNull();
    }

    @Test
    public void anadeTarjetasYCambiaSusCampos() {
        servidor.expect(once(), requestTo(GRAPHQL))
                .andExpect(jsonPath("$.query", containsString("addProjectV2ItemById")))
                .andExpect(jsonPath("$.variables.contenido").value("I_1"))
                .andRespond(withSuccess(json("{'data':{'addProjectV2ItemById':{'item':{'id':'ITEM'}}}}"), MediaType.APPLICATION_JSON));
        servidor.expect(once(), requestTo(GRAPHQL))
                .andExpect(jsonPath("$.query", containsString("singleSelectOptionId")))
                .andExpect(jsonPath("$.variables.opcion").value("o2"))
                .andRespond(withSuccess(json("{'data':{}}"), MediaType.APPLICATION_JSON));
        servidor.expect(once(), requestTo(GRAPHQL))
                .andExpect(jsonPath("$.query", containsString("date:")))
                .andExpect(jsonPath("$.variables.fecha").value("2026-12-01"))
                .andRespond(withSuccess(json("{'data':{}}"), MediaType.APPLICATION_JSON));
        servidor.expect(once(), requestTo(GRAPHQL))
                .andExpect(jsonPath("$.query", containsString("clearProjectV2ItemFieldValue")))
                .andRespond(withSuccess(json("{'data':{}}"), MediaType.APPLICATION_JSON));

        assertThat(api.anadeAlProyecto("tok", "P1", "I_1")).isEqualTo("ITEM");
        api.cambiaOpcion("tok", "P1", "ITEM", "ESTADO", "o2");
        api.cambiaFecha("tok", "P1", "ITEM", "INICIO", LocalDate.of(2026, 12, 1));
        api.cambiaFecha("tok", "P1", "ITEM", "FIN", null);

        servidor.verify();
    }

    @Test
    public void cambiarUnaOpcionANingunaVaciaElCampo() {
        servidor.expect(once(), requestTo(GRAPHQL))
                .andExpect(jsonPath("$.query", containsString("clearProjectV2ItemFieldValue")))
                .andExpect(jsonPath("$.variables.campo").value("PRIORIDAD"))
                .andRespond(withSuccess(json("{'data':{}}"), MediaType.APPLICATION_JSON));

        api.cambiaOpcion("tok", "P1", "ITEM", "PRIORIDAD", null);

        servidor.verify();
    }

    @Test
    public void laPrQueCerroUnaIssueEsLaDeSuUltimoCierreSiEstaMergeada() {
        servidor.expect(once(), requestTo(GRAPHQL))
                .andExpect(jsonPath("$.query", containsString("ClosedEvent")))
                .andExpect(jsonPath("$.variables.dueno").value("d"))
                .andExpect(jsonPath("$.variables.nombre").value("r"))
                .andExpect(jsonPath("$.variables.numero").value(5))
                .andRespond(withSuccess(json("{'data':{'repository':{'issue':{'timelineItems':{'nodes':["
                        + "{'closer':{'number':91,'merged':true}}]}}}}}"), MediaType.APPLICATION_JSON));
        servidor.expect(once(), requestTo(GRAPHQL))
                .andRespond(withSuccess(json("{'data':{'repository':{'issue':{'timelineItems':{'nodes':["
                        + "{'closer':{'oid':'abc123'}}]}}}}}"), MediaType.APPLICATION_JSON));

        assertThat(api.prQueCerro("tok", "d/r", 5)).isEqualTo(91);
        // Cerrada por un commit, no por una PR
        assertThat(api.prQueCerro("tok", "d/r", 6)).isNull();
        servidor.verify();
    }

    @Test
    public void losTablerosDelRepositorioSonSusProyectosAbiertos() {
        servidor.expect(once(), requestTo(GRAPHQL))
                .andExpect(jsonPath("$.query", containsString("projectsV2")))
                .andExpect(jsonPath("$.variables.dueno").value("d"))
                .andExpect(jsonPath("$.variables.nombre").value("r"))
                .andRespond(withSuccess(json("{'data':{'repository':{'projectsV2':{'nodes':["
                        + "{'id':'P1','title':'Tablero','url':'https://github.com/users/d/projects/9','closed':false},"
                        + "{'id':'P2','title':'Viejo','url':'https://github.com/users/d/projects/3','closed':true}]}}}}"),
                        MediaType.APPLICATION_JSON));

        List<ProyectoGitHub> proyectos = api.proyectosDelRepo("tok", "d/r");

        assertThat(proyectos).extracting(ProyectoGitHub::getTitulo).containsExactly("Tablero");
        assertThat(proyectos.get(0).getUrl()).isEqualTo("https://github.com/users/d/projects/9");
        servidor.verify();
    }
}
