package madstodolist.config;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.client.ClientHttpRequest;
import org.springframework.web.client.RestTemplate;

import java.net.URI;

import static org.assertj.core.api.Assertions.assertThat;

// El cliente HTTP de GitHub tiene que admitir PATCH: con él se actualizan issues y milestones.
// Solo se crea la petición, no se envía (no hace falta red).
@SpringBootTest
public class OAuthConfigTest {

    @Autowired
    @Qualifier("restTemplateOAuth")
    RestTemplate restTemplate;

    @Test
    public void elClienteDeGitHubAdmitePatch() throws Exception {
        ClientHttpRequest peticion = restTemplate.getRequestFactory()
                .createRequest(URI.create("https://api.github.com/repos/a/b/issues/1"), HttpMethod.PATCH);

        assertThat(peticion.getMethod()).isEqualTo(HttpMethod.PATCH);
    }
}
