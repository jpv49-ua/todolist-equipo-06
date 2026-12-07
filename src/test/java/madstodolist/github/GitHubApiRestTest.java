package madstodolist.github;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestTemplate;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.ExpectedCount.once;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

// Llamadas a la API REST de GitHub (simulada con MockRestServiceServer)
@SpringBootTest
public class GitHubApiRestTest {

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

    private static LocalDateTime local(String utc) {
        return ZonedDateTime.parse(utc).withZoneSameInstant(ZoneId.systemDefault()).toLocalDateTime();
    }

    @Test
    public void leeUnRepositorioYSusPermisos() {
        servidor.expect(once(), requestTo("https://api.github.com/repos/dueno/repo"))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer tok"))
                .andRespond(withSuccess("{\"full_name\":\"Dueno/repo\",\"private\":false,"
                        + "\"permissions\":{\"push\":true}}", MediaType.APPLICATION_JSON));
        servidor.expect(once(), requestTo("https://api.github.com/repos/dueno/no-existe"))
                .andRespond(withStatus(HttpStatus.NOT_FOUND));

        RepoGitHub repo = api.repositorio("tok", "dueno/repo");

        assertThat(repo.getNombreCompleto()).isEqualTo("Dueno/repo");
        assertThat(repo.isPublico()).isTrue();
        assertThat(repo.isPuedeEscribir()).isTrue();
        assertThatThrownBy(() -> api.repositorio("tok", "dueno/no-existe"))
                .isInstanceOf(GitHubApiException.class).hasMessageContaining("dueno/no-existe");
        servidor.verify();
    }

    @Test
    public void listaLosReposPublicosEnLosQuePuedeEscribir() {
        servidor.expect(once(), requestTo("https://api.github.com/user/repos?per_page=100&sort=pushed"))
                .andRespond(withSuccess("[{\"full_name\":\"a/publico\",\"private\":false,\"permissions\":{\"push\":true}},"
                        + "{\"full_name\":\"a/privado\",\"private\":true,\"permissions\":{\"push\":true}},"
                        + "{\"full_name\":\"b/lectura\",\"private\":false,\"permissions\":{\"push\":false}}]",
                        MediaType.APPLICATION_JSON));

        assertThat(api.reposConEscritura("tok")).extracting("nombreCompleto").containsExactly("a/publico");
    }

    @Test
    public void listaLasIssuesPorPaginasSinLasPullRequests() {
        HttpHeaders siguiente = new HttpHeaders();
        siguiente.add(HttpHeaders.LINK, "<https://api.github.com/repositories/1/issues?page=2>; rel=\"next\"");
        servidor.expect(once(), requestTo("https://api.github.com/repos/d/r/issues?state=all&per_page=100&since=2026-03-01T09:00:00Z"))
                .andRespond(withSuccess("[{\"number\":1,\"title\":\"Uno\",\"body\":\"Cuerpo\",\"state\":\"open\","
                        + "\"user\":{\"login\":\"ana\"},\"assignees\":[{\"login\":\"luis\"}],\"labels\":[{\"name\":\"backend\"}],"
                        + "\"created_at\":\"2026-02-01T10:00:00Z\",\"updated_at\":\"2026-03-02T11:00:00Z\"},"
                        + "{\"number\":2,\"title\":\"Una PR\",\"state\":\"open\",\"pull_request\":{}}]",
                        MediaType.APPLICATION_JSON).headers(siguiente));
        servidor.expect(once(), requestTo("https://api.github.com/repositories/1/issues?page=2"))
                .andRespond(withSuccess("[{\"number\":3,\"title\":\"Tres\",\"body\":null,\"state\":\"closed\","
                        + "\"state_reason\":\"not_planned\",\"closed_at\":\"2026-03-03T12:00:00Z\",\"user\":{\"login\":\"luis\"},"
                        + "\"assignees\":[],\"labels\":[],\"created_at\":\"2026-02-01T10:00:00Z\",\"updated_at\":\"2026-03-03T12:00:00Z\"}]",
                        MediaType.APPLICATION_JSON));

        List<IssueGitHub> issues = api.issues("tok", "d/r", local("2026-03-01T09:00:00Z"));

        servidor.verify();
        assertThat(issues).extracting("numero").containsExactly(1, 3);
        IssueGitHub uno = issues.get(0);
        assertThat(uno.getTitulo()).isEqualTo("Uno");
        assertThat(uno.getCuerpo()).isEqualTo("Cuerpo");
        assertThat(uno.isAbierta()).isTrue();
        assertThat(uno.getAutor()).isEqualTo("ana");
        assertThat(uno.getAssignees()).containsExactly("luis");
        assertThat(uno.getLabels()).containsExactly("backend");
        assertThat(uno.getCreadaEn()).isEqualTo(local("2026-02-01T10:00:00Z"));
        assertThat(uno.getActualizadaEn()).isEqualTo(local("2026-03-02T11:00:00Z"));
        IssueGitHub tres = issues.get(1);
        assertThat(tres.isAbierta()).isFalse();
        assertThat(tres.getMotivoCierre()).isEqualTo("not_planned");
        assertThat(tres.getCuerpo()).isNull();
        assertThat(tres.getCerradaEn()).isEqualTo(local("2026-03-03T12:00:00Z"));
    }

    @Test
    public void creaYActualizaIssuesMandandoSoloLoQueSeIndica() throws Exception {
        String respuesta = "{\"number\":7,\"title\":\"Nueva\",\"state\":\"open\",\"user\":{\"login\":\"ana\"},"
                + "\"assignees\":[],\"labels\":[],\"created_at\":\"2026-02-01T10:00:00Z\",\"updated_at\":\"2026-02-01T10:00:00Z\"}";
        servidor.expect(once(), requestTo("https://api.github.com/repos/d/r/issues"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().json("{\"title\":\"Nueva\",\"body\":\"Texto\",\"assignees\":[\"ana\"],"
                        + "\"labels\":[\"en progreso\"]}", true))
                .andRespond(withSuccess(respuesta, MediaType.APPLICATION_JSON));
        servidor.expect(once(), requestTo("https://api.github.com/repos/d/r/issues/7"))
                .andExpect(method(HttpMethod.PATCH))
                .andExpect(content().json("{\"state\":\"closed\",\"state_reason\":\"not_planned\"}", true))
                .andRespond(withSuccess(respuesta, MediaType.APPLICATION_JSON));

        IssueGitHub creada = api.creaIssue("tok", "d/r",
                new DatosIssue("Nueva", "Texto", true, null, List.of("ana"), List.of("en progreso")));
        api.actualizaIssue("tok", "d/r", 7, DatosIssue.cierre("not_planned"));

        servidor.verify();
        assertThat(creada.getNumero()).isEqualTo(7);
    }
}
