package madstodolist.github;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.*;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// API REST de GitHub (https://docs.github.com/en/rest), con el mismo cliente HTTP que el login
// (con tiempos límite). Al crear una issue con un estado cerrado, hay que cerrarla después con
// actualizaIssue. Las fechas de GitHub van en UTC; aquí se pasan a la hora local.
@Component
public class GitHubApiRest implements GitHubApi {

    static final String URL_API = "https://api.github.com";
    // Como mucho 20 páginas de 100 issues en cada sincronización
    private static final int MAX_PAGINAS = 20;
    private static final Pattern SIGUIENTE = Pattern.compile("<([^>]+)>;\\s*rel=\"next\"");

    private final RestTemplate restTemplate;

    public GitHubApiRest(@Qualifier("restTemplateOAuth") RestTemplate restTemplate) {
        this.restTemplate = restTemplate;
    }

    private static HttpHeaders cabeceras(String token) {
        HttpHeaders cabeceras = new HttpHeaders();
        cabeceras.setBearerAuth(token);
        cabeceras.set(HttpHeaders.ACCEPT, "application/vnd.github+json");
        cabeceras.set("X-GitHub-Api-Version", "2022-11-28");
        return cabeceras;
    }

    private ResponseEntity<JsonNode> llama(HttpMethod metodo, URI url, String token, Object cuerpo, String que) {
        try {
            ResponseEntity<JsonNode> respuesta = restTemplate.exchange(url, metodo,
                    new HttpEntity<>(cuerpo, cabeceras(token)), JsonNode.class);
            if (respuesta.getBody() == null) {
                throw new GitHubApiException("GitHub no ha devuelto datos (" + que + ")");
            }
            return respuesta;
        } catch (HttpClientErrorException.NotFound e) {
            throw new GitHubApiException("GitHub no encuentra " + que + ", o no tienes acceso", e);
        } catch (HttpClientErrorException.Unauthorized e) {
            throw new GitHubApiException("GitHub no ha aceptado el token. Vuelve a vincular GitHub en Cuenta", e);
        } catch (HttpClientErrorException.Forbidden e) {
            throw new GitHubApiException("GitHub no deja hacer esto (" + que + "): falta permiso o se ha "
                    + "superado el límite de peticiones", e);
        } catch (RestClientException e) {
            throw new GitHubApiException("No se ha podido conectar con GitHub (" + que + ")", e);
        }
    }

    private static URI url(String ruta) {
        return UriComponentsBuilder.fromHttpUrl(URL_API).path(ruta).build().encode().toUri();
    }

    private static RepoGitHub repo(JsonNode nodo) {
        return new RepoGitHub(nodo.path("full_name").asText(), !nodo.path("private").asBoolean(true),
                nodo.path("permissions").path("push").asBoolean(false));
    }

    @Override
    public RepoGitHub repositorio(String token, String repo) {
        return repo(llama(HttpMethod.GET, url("/repos/" + repo), token, null, "el repositorio " + repo).getBody());
    }

    @Override
    public List<RepoGitHub> reposConEscritura(String token) {
        URI url = UriComponentsBuilder.fromHttpUrl(URL_API).path("/user/repos")
                .queryParam("per_page", 100).queryParam("sort", "pushed").build().toUri();
        List<RepoGitHub> repos = new ArrayList<>();
        for (JsonNode nodo : llama(HttpMethod.GET, url, token, null, "tus repositorios").getBody()) {
            RepoGitHub repo = repo(nodo);
            if (repo.isPublico() && repo.isPuedeEscribir()) {
                repos.add(repo);
            }
        }
        return repos;
    }

    @Override
    public List<IssueGitHub> issues(String token, String repo, LocalDateTime desde) {
        UriComponentsBuilder builder = UriComponentsBuilder.fromHttpUrl(URL_API).path("/repos/" + repo + "/issues")
                .queryParam("state", "all").queryParam("per_page", 100);
        if (desde != null) {
            builder.queryParam("since", desde.atZone(ZoneId.systemDefault()).withZoneSameInstant(ZoneOffset.UTC)
                    .withNano(0).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME));
        }
        URI url = builder.build().encode().toUri();
        List<IssueGitHub> issues = new ArrayList<>();
        for (int pagina = 0; url != null && pagina < MAX_PAGINAS; pagina++) {
            ResponseEntity<JsonNode> respuesta = llama(HttpMethod.GET, url, token, null, "las issues de " + repo);
            for (JsonNode nodo : respuesta.getBody()) {
                // La API de issues también devuelve las pull requests
                if (!nodo.has("pull_request")) {
                    issues.add(issue(nodo));
                }
            }
            url = siguiente(respuesta.getHeaders());
        }
        return issues;
    }

    // Paginación: la cabecera Link trae la URL de la página siguiente
    private static URI siguiente(HttpHeaders cabeceras) {
        String link = cabeceras.getFirst(HttpHeaders.LINK);
        if (link == null) {
            return null;
        }
        Matcher m = SIGUIENTE.matcher(link);
        return m.find() ? URI.create(m.group(1)) : null;
    }

    @Override
    public IssueGitHub issue(String token, String repo, int numero) {
        return issue(llama(HttpMethod.GET, url("/repos/" + repo + "/issues/" + numero), token, null,
                "la issue #" + numero).getBody());
    }

    @Override
    public IssueGitHub creaIssue(String token, String repo, DatosIssue datos) {
        return issue(llama(HttpMethod.POST, url("/repos/" + repo + "/issues"), token, cuerpo(datos, false),
                "el repositorio " + repo).getBody());
    }

    @Override
    public IssueGitHub actualizaIssue(String token, String repo, int numero, DatosIssue datos) {
        return issue(llama(HttpMethod.PATCH, url("/repos/" + repo + "/issues/" + numero), token, cuerpo(datos, true),
                "la issue #" + numero).getBody());
    }

    // Al crear una issue no se manda el estado (conEstado false): siempre empieza abierta
    private static Map<String, Object> cuerpo(DatosIssue datos, boolean conEstado) {
        Map<String, Object> cuerpo = new LinkedHashMap<>();
        if (datos.getTitulo() != null) cuerpo.put("title", datos.getTitulo());
        if (datos.getCuerpo() != null) cuerpo.put("body", datos.getCuerpo());
        if (conEstado && datos.getAbierta() != null) {
            cuerpo.put("state", datos.getAbierta() ? "open" : "closed");
            if (!datos.getAbierta() && datos.getMotivoCierre() != null) {
                cuerpo.put("state_reason", datos.getMotivoCierre());
            }
        }
        if (datos.getAssignees() != null) cuerpo.put("assignees", datos.getAssignees());
        if (datos.getLabels() != null) cuerpo.put("labels", datos.getLabels());
        return cuerpo;
    }

    private static IssueGitHub issue(JsonNode nodo) {
        IssueGitHub issue = new IssueGitHub(nodo.path("number").asInt(), texto(nodo, "title"))
                .cuerpo(texto(nodo, "body"))
                .autor(texto(nodo.path("user"), "login"))
                .creada(fecha(nodo, "created_at"))
                .actualizada(fecha(nodo, "updated_at"));
        if ("closed".equals(nodo.path("state").asText())) {
            issue.cerrada(texto(nodo, "state_reason"), fecha(nodo, "closed_at"));
        }
        List<String> assignees = new ArrayList<>();
        nodo.path("assignees").forEach(a -> assignees.add(a.path("login").asText()));
        List<String> labels = new ArrayList<>();
        nodo.path("labels").forEach(l -> labels.add(l.path("name").asText()));
        return issue.assignees(assignees).labels(labels);
    }

    private static String texto(JsonNode nodo, String campo) {
        return nodo == null || !nodo.hasNonNull(campo) ? null : nodo.get(campo).asText();
    }

    private static LocalDateTime fecha(JsonNode nodo, String campo) {
        String texto = texto(nodo, campo);
        return texto == null ? null
                : OffsetDateTime.parse(texto).atZoneSameInstant(ZoneId.systemDefault()).toLocalDateTime();
    }
}
