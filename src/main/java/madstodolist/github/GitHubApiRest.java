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
        if (datos.isConMilestone()) cuerpo.put("milestone", datos.getMilestone());
        return cuerpo;
    }

    private static IssueGitHub issue(JsonNode nodo) {
        IssueGitHub issue = new IssueGitHub(nodo.path("number").asInt(), texto(nodo, "title"))
                .cuerpo(texto(nodo, "body"))
                .autor(texto(nodo.path("user"), "login"))
                .creada(fecha(nodo, "created_at"))
                .actualizada(fecha(nodo, "updated_at"))
                .nodo(texto(nodo, "node_id"));
        if ("closed".equals(nodo.path("state").asText())) {
            issue.cerrada(texto(nodo, "state_reason"), fecha(nodo, "closed_at"));
        }
        List<String> assignees = new ArrayList<>();
        nodo.path("assignees").forEach(a -> assignees.add(a.path("login").asText()));
        List<String> labels = new ArrayList<>();
        nodo.path("labels").forEach(l -> labels.add(l.path("name").asText()));
        if (nodo.path("milestone").hasNonNull("number")) {
            issue.milestone(nodo.path("milestone").path("number").asInt());
        }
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

    // --- Labels y milestones ---

    // Todas las páginas de una lista
    private List<JsonNode> todas(String token, URI url, String que) {
        List<JsonNode> elementos = new ArrayList<>();
        for (int pagina = 0; url != null && pagina < MAX_PAGINAS; pagina++) {
            ResponseEntity<JsonNode> respuesta = llama(HttpMethod.GET, url, token, null, que);
            respuesta.getBody().forEach(elementos::add);
            url = siguiente(respuesta.getHeaders());
        }
        return elementos;
    }

    // Para las peticiones que no devuelven nada (DELETE responde 204)
    private void borra(URI url, String token, String que) {
        try {
            restTemplate.exchange(url, HttpMethod.DELETE, new HttpEntity<>(cabeceras(token)), Void.class);
        } catch (HttpClientErrorException.NotFound e) {
            // Ya no estaba
        } catch (RestClientException e) {
            throw new GitHubApiException("No se ha podido borrar " + que + " en GitHub", e);
        }
    }

    private static LabelGitHub label(JsonNode nodo) {
        return new LabelGitHub(nodo.path("id").asText(), nodo.path("name").asText(), nodo.path("color").asText());
    }

    @Override
    public List<LabelGitHub> labels(String token, String repo) {
        URI url = UriComponentsBuilder.fromHttpUrl(URL_API).path("/repos/" + repo + "/labels")
                .queryParam("per_page", 100).build().encode().toUri();
        List<LabelGitHub> labels = new ArrayList<>();
        todas(token, url, "las labels de " + repo).forEach(n -> labels.add(label(n)));
        return labels;
    }

    @Override
    public LabelGitHub creaLabel(String token, String repo, String nombre, String color) {
        Map<String, Object> cuerpo = new LinkedHashMap<>();
        cuerpo.put("name", nombre);
        cuerpo.put("color", color);
        return label(llama(HttpMethod.POST, url("/repos/" + repo + "/labels"), token, cuerpo, "la label " + nombre).getBody());
    }

    @Override
    public void borraLabel(String token, String repo, String nombre) {
        borra(UriComponentsBuilder.fromHttpUrl(URL_API).pathSegment("repos").path("/" + repo)
                .pathSegment("labels", nombre).build().encode().toUri(), token, "la label " + nombre);
    }

    private static MilestoneGitHub milestone(JsonNode nodo) {
        MilestoneGitHub milestone = new MilestoneGitHub(nodo.path("number").asInt(), texto(nodo, "title"))
                .descripcion(texto(nodo, "description"))
                .actualizado(fecha(nodo, "updated_at"));
        // due_on es un instante; el día es el de la fecha en UTC
        String limite = texto(nodo, "due_on");
        if (limite != null) {
            milestone.fechaLimite(LocalDate.parse(limite.substring(0, 10)));
        }
        if ("closed".equals(nodo.path("state").asText())) {
            milestone.cerrado();
        }
        return milestone;
    }

    @Override
    public List<MilestoneGitHub> milestones(String token, String repo) {
        URI url = UriComponentsBuilder.fromHttpUrl(URL_API).path("/repos/" + repo + "/milestones")
                .queryParam("state", "all").queryParam("per_page", 100).build().encode().toUri();
        List<MilestoneGitHub> milestones = new ArrayList<>();
        todas(token, url, "los milestones de " + repo).forEach(n -> milestones.add(milestone(n)));
        return milestones;
    }

    private static Map<String, Object> cuerpo(DatosMilestone datos) {
        Map<String, Object> cuerpo = new LinkedHashMap<>();
        cuerpo.put("title", datos.getTitulo());
        cuerpo.put("state", datos.isAbierto() ? "open" : "closed");
        cuerpo.put("description", datos.getDescripcion() == null ? "" : datos.getDescripcion());
        cuerpo.put("due_on", datos.getFechaLimite() == null ? null : datos.getFechaLimite() + "T12:00:00Z");
        return cuerpo;
    }

    @Override
    public MilestoneGitHub creaMilestone(String token, String repo, DatosMilestone datos) {
        return milestone(llama(HttpMethod.POST, url("/repos/" + repo + "/milestones"), token, cuerpo(datos),
                "el milestone " + datos.getTitulo()).getBody());
    }

    @Override
    public MilestoneGitHub actualizaMilestone(String token, String repo, int numero, DatosMilestone datos) {
        return milestone(llama(HttpMethod.PATCH, url("/repos/" + repo + "/milestones/" + numero), token, cuerpo(datos),
                "el milestone #" + numero).getBody());
    }

    @Override
    public void borraMilestone(String token, String repo, int numero) {
        borra(url("/repos/" + repo + "/milestones/" + numero), token, "el milestone #" + numero);
    }

    // --- Tableros de GitHub Projects (API GraphQL: https://docs.github.com/en/graphql) ---

    static final String URL_GRAPHQL = URL_API + "/graphql";
    private static final Pattern URL_PROYECTO =
            Pattern.compile("^https://github\\.com/(users|orgs)/([^/]+)/projects/(\\d+)(/.*)?$");

    private JsonNode graphql(String token, String consulta, Map<String, Object> variables, String que) {
        Map<String, Object> cuerpo = new LinkedHashMap<>();
        cuerpo.put("query", consulta);
        cuerpo.put("variables", variables);
        JsonNode respuesta = llama(HttpMethod.POST, URI.create(URL_GRAPHQL), token, cuerpo, que).getBody();
        // GraphQL responde 200 aunque falle: los errores vienen en «errors»
        if (respuesta.has("errors") && respuesta.get("errors").size() > 0) {
            List<String> mensajes = new ArrayList<>();
            respuesta.get("errors").forEach(e -> mensajes.add(e.path("message").asText()));
            throw new GitHubApiException("GitHub no ha podido con " + que + ": " + String.join(". ", mensajes));
        }
        return respuesta.path("data");
    }

    private static Map<String, Object> variables(Object... claveValor) {
        Map<String, Object> variables = new LinkedHashMap<>();
        for (int i = 0; i < claveValor.length; i += 2) {
            variables.put((String) claveValor[i], claveValor[i + 1]);
        }
        return variables;
    }

    @Override
    public Integer prQueCerro(String token, String repo, int numero) {
        String[] partes = repo.split("/", 2);
        String consulta = "query($dueno: String!, $nombre: String!, $numero: Int!) { repository(owner: $dueno, name: $nombre) { "
                + "issue(number: $numero) { timelineItems(itemTypes: [CLOSED_EVENT], last: 1) { nodes { "
                + "... on ClosedEvent { closer { ... on PullRequest { number merged } ... on Commit { oid } } } } } } } }";
        JsonNode eventos = graphql(token, consulta, variables("dueno", partes[0], "nombre", partes[1], "numero", numero),
                "la issue #" + numero).path("repository").path("issue").path("timelineItems").path("nodes");
        for (JsonNode evento : eventos) {
            JsonNode cierre = evento.path("closer");
            if (cierre.hasNonNull("number") && cierre.path("merged").asBoolean(false)) {
                return cierre.get("number").asInt();
            }
        }
        return null;
    }

    @Override
    public List<ProyectoGitHub> proyectosDelRepo(String token, String repo) {
        String[] partes = repo.split("/", 2);
        String consulta = "query($dueno: String!, $nombre: String!) { repository(owner: $dueno, name: $nombre) { "
                + "projectsV2(first: 20) { nodes { id title url closed } } } }";
        JsonNode nodos = graphql(token, consulta, variables("dueno", partes[0], "nombre", partes[1]),
                "los tableros de " + repo).path("repository").path("projectsV2").path("nodes");
        List<ProyectoGitHub> proyectos = new ArrayList<>();
        for (JsonNode nodo : nodos) {
            if (nodo.hasNonNull("id") && !nodo.path("closed").asBoolean(false)) {
                proyectos.add(new ProyectoGitHub(nodo.get("id").asText(), nodo.path("title").asText(),
                        nodo.path("url").asText(), new ArrayList<>()));
            }
        }
        return proyectos;
    }

    @Override
    public ProyectoGitHub proyecto(String token, String url) {
        Matcher m = URL_PROYECTO.matcher(url == null ? "" : url.trim());
        if (!m.matches()) {
            throw new GitHubApiException("La dirección no es la de un tablero de GitHub Projects "
                    + "(https://github.com/users/<dueño>/projects/<n>)");
        }
        String tipo = m.group(1).equals("users") ? "user" : "organization";
        String consulta = "query($login: String!, $numero: Int!) { " + tipo + "(login: $login) { projectV2(number: $numero) { "
                + "id title url fields(first: 50) { nodes { "
                + "... on ProjectV2FieldCommon { id name dataType } "
                + "... on ProjectV2SingleSelectField { options { id name } } } } } } }";
        JsonNode proyecto = graphql(token, consulta, variables("login", m.group(2), "numero", Integer.valueOf(m.group(3))),
                "el tablero").path(tipo).path("projectV2");
        if (proyecto.isMissingNode() || proyecto.isNull()) {
            throw new GitHubApiException("GitHub no encuentra el tablero " + url + ", o no tienes acceso");
        }
        List<CampoGitHub> campos = new ArrayList<>();
        for (JsonNode campo : proyecto.path("fields").path("nodes")) {
            String tipoCampo = campo.path("dataType").asText();
            if (tipoCampo.equals("SINGLE_SELECT")) {
                Map<String, String> opciones = new LinkedHashMap<>();
                campo.path("options").forEach(o -> opciones.put(o.path("name").asText(), o.path("id").asText()));
                campos.add(CampoGitHub.seleccion(campo.path("id").asText(), campo.path("name").asText(), opciones));
            } else if (tipoCampo.equals("DATE")) {
                campos.add(CampoGitHub.fecha(campo.path("id").asText(), campo.path("name").asText()));
            }
        }
        return new ProyectoGitHub(proyecto.path("id").asText(), proyecto.path("title").asText(),
                proyecto.path("url").asText(url), campos);
    }

    @Override
    public List<TarjetaGitHub> tarjetas(String token, String proyectoId) {
        String consulta = "query($proyecto: ID!, $despues: String) { node(id: $proyecto) { ... on ProjectV2 { "
                + "items(first: 100, after: $despues) { pageInfo { hasNextPage endCursor } nodes { id updatedAt "
                + "content { ... on Issue { number repository { nameWithOwner } } } "
                + "fieldValues(first: 30) { nodes { "
                + "... on ProjectV2ItemFieldSingleSelectValue { optionId field { ... on ProjectV2FieldCommon { id } } } "
                + "... on ProjectV2ItemFieldDateValue { date field { ... on ProjectV2FieldCommon { id } } } } } } } } } }";
        List<TarjetaGitHub> tarjetas = new ArrayList<>();
        String despues = null;
        for (int pagina = 0; pagina < MAX_PAGINAS; pagina++) {
            JsonNode items = graphql(token, consulta, variables("proyecto", proyectoId, "despues", despues),
                    "las tarjetas del tablero").path("node").path("items");
            for (JsonNode item : items.path("nodes")) {
                JsonNode contenido = item.path("content");
                if (!contenido.hasNonNull("number")) {
                    // Borradores y pull requests
                    continue;
                }
                TarjetaGitHub tarjeta = new TarjetaGitHub(item.path("id").asText(),
                        contenido.path("repository").path("nameWithOwner").asText(), contenido.path("number").asInt(),
                        fecha(item, "updatedAt"));
                for (JsonNode valor : item.path("fieldValues").path("nodes")) {
                    String campo = valor.path("field").path("id").asText(null);
                    if (campo == null) {
                        continue;
                    }
                    if (valor.hasNonNull("optionId")) {
                        tarjeta.opcion(campo, valor.get("optionId").asText());
                    } else if (valor.hasNonNull("date")) {
                        tarjeta.fecha(campo, LocalDate.parse(valor.get("date").asText().substring(0, 10)));
                    }
                }
                tarjetas.add(tarjeta);
            }
            JsonNode paginas = items.path("pageInfo");
            if (!paginas.path("hasNextPage").asBoolean(false)) {
                break;
            }
            despues = paginas.path("endCursor").asText();
        }
        return tarjetas;
    }

    @Override
    public String anadeAlProyecto(String token, String proyectoId, String issueNodo) {
        String consulta = "mutation($proyecto: ID!, $contenido: ID!) { addProjectV2ItemById(input: "
                + "{projectId: $proyecto, contentId: $contenido}) { item { id } } }";
        String item = graphql(token, consulta, variables("proyecto", proyectoId, "contenido", issueNodo),
                "añadir la tarjeta al tablero").path("addProjectV2ItemById").path("item").path("id").asText(null);
        if (item == null) {
            throw new GitHubApiException("GitHub no ha añadido la tarjeta al tablero");
        }
        return item;
    }

    @Override
    public void cambiaOpcion(String token, String proyectoId, String itemId, String campoId, String opcionId) {
        if (opcionId == null) {
            vaciaCampo(token, proyectoId, itemId, campoId);
            return;
        }
        String consulta = "mutation($proyecto: ID!, $item: ID!, $campo: ID!, $opcion: String!) { "
                + "updateProjectV2ItemFieldValue(input: {projectId: $proyecto, itemId: $item, fieldId: $campo, "
                + "value: {singleSelectOptionId: $opcion}}) { projectV2Item { id } } }";
        graphql(token, consulta, variables("proyecto", proyectoId, "item", itemId, "campo", campoId, "opcion", opcionId),
                "mover la tarjeta del tablero");
    }

    @Override
    public void cambiaFecha(String token, String proyectoId, String itemId, String campoId, LocalDate fecha) {
        if (fecha == null) {
            vaciaCampo(token, proyectoId, itemId, campoId);
            return;
        }
        String consulta = "mutation($proyecto: ID!, $item: ID!, $campo: ID!, $fecha: Date!) { "
                + "updateProjectV2ItemFieldValue(input: {projectId: $proyecto, itemId: $item, fieldId: $campo, "
                + "value: {date: $fecha}}) { projectV2Item { id } } }";
        graphql(token, consulta, variables("proyecto", proyectoId, "item", itemId, "campo", campoId,
                "fecha", fecha.toString()), "cambiar la fecha de la tarjeta");
    }

    private void vaciaCampo(String token, String proyectoId, String itemId, String campoId) {
        String consulta = "mutation($proyecto: ID!, $item: ID!, $campo: ID!) { clearProjectV2ItemFieldValue(input: "
                + "{projectId: $proyecto, itemId: $item, fieldId: $campo}) { projectV2Item { id } } }";
        graphql(token, consulta, variables("proyecto", proyectoId, "item", itemId, "campo", campoId),
                "vaciar el campo de la tarjeta");
    }
}
