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

import static madstodolist.oauth.GitHubOAuth.texto;

import static madstodolist.service.ExcepcionConCodigo.args;

// Inicio de sesión con Google (OpenID Connect), para cuentas de Gmail o Google Workspace.
// Documentación: https://developers.google.com/identity/openid-connect/openid-connect
@Component
public class GoogleOAuth implements ProveedorOAuth {

    static final String URL_AUTORIZACION = "https://accounts.google.com/o/oauth2/v2/auth";
    static final String URL_TOKEN = "https://oauth2.googleapis.com/token";
    static final String URL_USERINFO = "https://openidconnect.googleapis.com/v1/userinfo";

    private final RestTemplate restTemplate;
    private final String clientId;
    private final String clientSecret;

    public GoogleOAuth(@Qualifier("restTemplateOAuth") RestTemplate restTemplate,
                       @Value("${oauth.google.client-id:}") String clientId,
                       @Value("${oauth.google.client-secret:}") String clientSecret) {
        this.restTemplate = restTemplate;
        this.clientId = clientId.trim();
        this.clientSecret = clientSecret.trim();
    }

    @Override
    public String getId() {
        return "google";
    }

    @Override
    public String getNombre() {
        return "Google";
    }

    @Override
    public ProveedorLogin getProveedorLogin() {
        return ProveedorLogin.GOOGLE;
    }

    @Override
    public boolean isConfigurado() {
        return !clientId.isEmpty() && !clientSecret.isEmpty();
    }

    @Override
    public String urlAutorizacion(String redirectUri, String state) {
        // select_account: deja elegir cuenta aunque el navegador tenga una sola abierta
        return UriComponentsBuilder.fromHttpUrl(URL_AUTORIZACION)
                .queryParam("client_id", clientId)
                .queryParam("redirect_uri", redirectUri)
                .queryParam("response_type", "code")
                .queryParam("scope", "openid email profile")
                .queryParam("state", state)
                .queryParam("prompt", "select_account")
                .encode().toUriString();
    }

    @Override
    public CuentaExterna obtenCuenta(String codigo, String redirectUri) {
        try {
            HttpHeaders cabeceras = new HttpHeaders();
            cabeceras.setContentType(MediaType.APPLICATION_FORM_URLENCODED);
            MultiValueMap<String, String> parametros = new LinkedMultiValueMap<>();
            parametros.add("client_id", clientId);
            parametros.add("client_secret", clientSecret);
            parametros.add("code", codigo);
            parametros.add("redirect_uri", redirectUri);
            parametros.add("grant_type", "authorization_code");
            JsonNode respuesta = restTemplate.postForObject(URL_TOKEN, new HttpEntity<>(parametros, cabeceras), JsonNode.class);
            String token = texto(respuesta, "access_token");
            if (token == null)
                throw new OAuthException("oauth.error.loginRechazadoGoogle", args());

            HttpHeaders autorizacion = new HttpHeaders();
            autorizacion.setBearerAuth(token);
            JsonNode usuario = restTemplate.exchange(URL_USERINFO, HttpMethod.GET, new HttpEntity<>(autorizacion), JsonNode.class).getBody();
            String email = texto(usuario, "email");
            if (email == null || !usuario.path("email_verified").asBoolean())
                throw new OAuthException("oauth.error.sinEmailGoogle", args());

            return new CuentaExterna(null, email, texto(usuario, "name"));
        } catch (RestClientException e) {
            throw new OAuthException("oauth.error.noConecta", args("Google"), e);
        }
    }
}
