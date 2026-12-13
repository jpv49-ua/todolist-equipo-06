package madstodolist.oauth;

import com.fasterxml.jackson.databind.JsonNode;
import madstodolist.github.TokenGitHub;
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

import java.time.LocalDateTime;
import java.util.Collections;

import static madstodolist.service.ExcepcionConCodigo.args;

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
                throw new OAuthException("oauth.error.sinUsuario", args());

            // El email principal y verificado de la cuenta
            String email = null;
            for (JsonNode e : get("/user/emails", token)) {
                if (e.path("primary").asBoolean() && e.path("verified").asBoolean()) {
                    email = texto(e, "email");
                    break;
                }
            }
            if (email == null)
                throw new OAuthException("oauth.error.sinEmailGitHub", args());

            return new CuentaExterna(login, email, texto(usuario, "name"));
        } catch (RestClientException e) {
            throw new OAuthException("oauth.error.noConecta", args("GitHub"), e);
        }
    }

    // Vinculación para sincronizar (aparte del login): pide escribir en los repositorios
    // públicos (issues, labels y milestones) y en los tableros de GitHub Projects
    public String urlVinculacion(String redirectUri, String state) {
        return UriComponentsBuilder.fromHttpUrl(URL_AUTORIZACION)
                .queryParam("client_id", clientId)
                .queryParam("redirect_uri", redirectUri)
                .queryParam("scope", "public_repo project")
                .queryParam("state", state)
                .queryParam("allow_signup", "false")
                .encode().toUriString();
    }

    // Cambia el código de la vinculación por el token (y su refresh token) y lee el usuario
    public TokenGitHub obtenTokenVinculacion(String codigo, String redirectUri) {
        try {
            MultiValueMap<String, String> parametros = new LinkedMultiValueMap<>();
            parametros.add("code", codigo);
            parametros.add("redirect_uri", redirectUri);
            JsonNode respuesta = postToken(parametros);
            String acceso = texto(respuesta, "access_token");
            if (acceso == null)
                throw rechazo("oauth.error.vinculacionRechazada", respuesta);
            String login = texto(get("/user", acceso), "login");
            if (login == null)
                throw new OAuthException("oauth.error.sinUsuario", args());
            return token(login, respuesta);
        } catch (RestClientException e) {
            throw new OAuthException("oauth.error.noConecta", args("GitHub"), e);
        }
    }

    // Pide un token nuevo con el refresh token (que también se renueva). Si GitHub lo rechaza
    // (caducado o revocado), OAuthException.
    public TokenGitHub renuevaToken(String refreshToken) {
        try {
            MultiValueMap<String, String> parametros = new LinkedMultiValueMap<>();
            parametros.add("grant_type", "refresh_token");
            parametros.add("refresh_token", refreshToken);
            JsonNode respuesta = postToken(parametros);
            if (texto(respuesta, "access_token") == null)
                throw rechazo("oauth.error.renovacionRechazada", respuesta);
            return token(null, respuesta);
        } catch (RestClientException e) {
            throw new OAuthException("oauth.error.noConectaRenovar", args(), e);
        }
    }

    private JsonNode postToken(MultiValueMap<String, String> parametros) {
        HttpHeaders cabeceras = new HttpHeaders();
        cabeceras.setContentType(MediaType.APPLICATION_FORM_URLENCODED);
        cabeceras.setAccept(Collections.singletonList(MediaType.APPLICATION_JSON));
        parametros.add("client_id", clientId);
        parametros.add("client_secret", clientSecret);
        return restTemplate.postForObject(URL_TOKEN, new HttpEntity<>(parametros, cabeceras), JsonNode.class);
    }

    // Sin expires_in, el token no caduca (la OAuth App no tiene «Expire user access tokens»)
    private static TokenGitHub token(String login, JsonNode respuesta) {
        LocalDateTime ahora = LocalDateTime.now();
        return new TokenGitHub(login, texto(respuesta, "access_token"), texto(respuesta, "refresh_token"),
                respuesta.hasNonNull("expires_in") ? ahora.plusSeconds(respuesta.get("expires_in").asLong()) : null,
                respuesta.hasNonNull("refresh_token_expires_in")
                        ? ahora.plusSeconds(respuesta.get("refresh_token_expires_in").asLong()) : null);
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
            throw rechazo("oauth.error.loginRechazadoGitHub", respuesta);
        return token;
    }

    private JsonNode get(String ruta, String token) {
        HttpHeaders cabeceras = new HttpHeaders();
        cabeceras.setBearerAuth(token);
        cabeceras.set(HttpHeaders.ACCEPT, "application/vnd.github+json");
        JsonNode respuesta = restTemplate.exchange(URL_API + ruta, HttpMethod.GET, new HttpEntity<>(cabeceras), JsonNode.class).getBody();
        if (respuesta == null)
            throw new OAuthException("oauth.error.sinDatos", args());
        return respuesta;
    }

    // GitHub no ha dado el token: el motivo es su error (que no se traduce), o «sin respuesta» o
    // «sin token» si no lo dice, cada uno con su código (<codigo>.sinRespuesta, <codigo>.sinToken)
    private static OAuthException rechazo(String codigo, JsonNode respuesta) {
        if (respuesta == null) {
            return new OAuthException(codigo + ".sinRespuesta", args());
        }
        String error = respuesta.path("error").asText(null);
        if (error == null) {
            return new OAuthException(codigo + ".sinToken", args());
        }
        return new OAuthException(codigo, args(error));
    }

    static String texto(JsonNode nodo, String campo) {
        if (nodo == null || !nodo.hasNonNull(campo))
            return null;
        String valor = nodo.get(campo).asText().trim();
        return valor.isEmpty() ? null : valor;
    }
}
