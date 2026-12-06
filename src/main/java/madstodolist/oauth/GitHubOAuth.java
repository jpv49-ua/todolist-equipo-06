package madstodolist.oauth;

import com.fasterxml.jackson.databind.JsonNode;
import madstodolist.service.UsuarioService.ProveedorLogin;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.Collections;

// Inicio de sesión con GitHub (OAuth App).
// Documentación: https://docs.github.com/en/apps/oauth-apps/building-oauth-apps/authorizing-oauth-apps
@Component
public class GitHubOAuth implements ProveedorOAuth {

    static final String URL_AUTORIZACION = "https://github.com/login/oauth/authorize";
    static final String URL_TOKEN = "https://github.com/login/oauth/access_token";
    static final String URL_API = "https://api.github.com";

    private final RestTemplate restTemplate;
    private final String clientId;
    private final String clientSecret;

    public GitHubOAuth(@Qualifier("restTemplateOAuth") RestTemplate restTemplate,
                       @Value("${oauth.github.client-id:}") String clientId,
                       @Value("${oauth.github.client-secret:}") String clientSecret) {
        this.restTemplate = restTemplate;
        this.clientId = clientId.trim();
        this.clientSecret = clientSecret.trim();
    }

    @Override
    public String getId() {
        return "github";
    }

    @Override
    public String getNombre() {
        return "GitHub";
    }

    @Override
    public ProveedorLogin getProveedorLogin() {
        return ProveedorLogin.GITHUB;
    }

    @Override
    public boolean isConfigurado() {
        return !clientId.isEmpty() && !clientSecret.isEmpty();
    }

    @Override
    public String urlAutorizacion(String redirectUri, String state) {
        // user:email da acceso a los emails de la cuenta, aunque no sean públicos
        return UriComponentsBuilder.fromHttpUrl(URL_AUTORIZACION)
                .queryParam("client_id", clientId)
                .queryParam("redirect_uri", redirectUri)
                .queryParam("scope", "user:email")
                .queryParam("state", state)
                .queryParam("allow_signup", "false")
                .encode().toUriString();
    }

    @Override
    public CuentaExterna obtenCuenta(String codigo, String redirectUri) {
        try {
            String token = pideToken(codigo, redirectUri);

            JsonNode usuario = get("/user", token);
            String login = texto(usuario, "login");
            if (login == null)
                throw new OAuthException("GitHub no ha devuelto el usuario");

            // El email principal y verificado de la cuenta
            String email = null;
            for (JsonNode e : get("/user/emails", token)) {
                if (e.path("primary").asBoolean() && e.path("verified").asBoolean()) {
                    email = texto(e, "email");
                    break;
                }
            }
            if (email == null)
                throw new OAuthException("Tu cuenta de GitHub no tiene un email principal verificado");

            return new CuentaExterna(login, email, texto(usuario, "name"));
        } catch (RestClientException e) {
            throw new OAuthException("No se ha podido conectar con GitHub. Inténtalo de nuevo", e);
        }
    }

    private String pideToken(String codigo, String redirectUri) {
        HttpHeaders cabeceras = new HttpHeaders();
        cabeceras.setContentType(MediaType.APPLICATION_FORM_URLENCODED);
        cabeceras.setAccept(Collections.singletonList(MediaType.APPLICATION_JSON));
        MultiValueMap<String, String> parametros = new LinkedMultiValueMap<>();
        parametros.add("client_id", clientId);
        parametros.add("client_secret", clientSecret);
        parametros.add("code", codigo);
        parametros.add("redirect_uri", redirectUri);

        JsonNode respuesta = restTemplate.postForObject(URL_TOKEN, new HttpEntity<>(parametros, cabeceras), JsonNode.class);
        String token = texto(respuesta, "access_token");
        if (token == null)
            // p.ej. bad_verification_code si el código ha caducado o ya se ha usado
            throw new OAuthException("GitHub no ha aceptado el inicio de sesión ("
                    + (respuesta == null ? "sin respuesta" : respuesta.path("error").asText("sin token")) + ")");
        return token;
    }

    private JsonNode get(String ruta, String token) {
        HttpHeaders cabeceras = new HttpHeaders();
        cabeceras.setBearerAuth(token);
        cabeceras.set(HttpHeaders.ACCEPT, "application/vnd.github+json");
        JsonNode respuesta = restTemplate.exchange(URL_API + ruta, HttpMethod.GET, new HttpEntity<>(cabeceras), JsonNode.class).getBody();
        if (respuesta == null)
            throw new OAuthException("GitHub no ha devuelto datos");
        return respuesta;
    }

    static String texto(JsonNode nodo, String campo) {
        if (nodo == null || !nodo.hasNonNull(campo))
            return null;
        String valor = nodo.get(campo).asText().trim();
        return valor.isEmpty() ? null : valor;
    }
}
