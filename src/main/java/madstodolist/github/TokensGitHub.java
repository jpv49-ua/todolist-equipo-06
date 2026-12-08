package madstodolist.github;

import madstodolist.model.Usuario;
import madstodolist.oauth.GitHubOAuth;
import madstodolist.oauth.OAuthException;
import madstodolist.repository.UsuarioRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;

// Tokens de GitHub de cada usuario para sincronizar con su nombre: se guardan cifrados, se
// renuevan solos con el refresh token cuando caducan y se borran al desvincular o si GitHub
// ya no los acepta. Solo está activo con APP_CLAVE_CIFRADO y el login con GitHub configurado.
@Service
public class TokensGitHub {

    private static final Logger logger = LoggerFactory.getLogger(TokensGitHub.class);

    // Se renueva un poco antes de que caduque, para que no caduque a mitad de una sincronización
    private static final long MARGEN_SEGUNDOS = 60;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private CifradoTokens cifrado;

    @Autowired
    private GitHubOAuth gitHubOAuth;

    public boolean estaActivo() {
        return cifrado.estaActivo() && gitHubOAuth.isConfigurado();
    }

    private Usuario usuario(Long idUsuario) {
        return usuarioRepository.findById(idUsuario)
                .orElseThrow(() -> new TokensGitHubException("No existe el usuario " + idUsuario));
    }

    // Guarda el token de la vinculación. Tiene que ser de la cuenta de GitHub del usuario; si aún
    // no tiene ninguna, se le asigna esa, siempre que no sea ya de otro usuario.
    @Transactional
    public void guarda(Long idUsuario, TokenGitHub token) {
        Usuario usuario = usuario(idUsuario);
        String login = token.getLogin();
        if (usuario.getGithubLogin() == null) {
            Optional<Usuario> otro = usuarioRepository.findByGithubLoginIgnoreCase(login);
            if (otro.isPresent() && !otro.get().getId().equals(idUsuario)) {
                throw new TokensGitHubException("La cuenta de GitHub @" + login + " ya es de otro usuario");
            }
            usuario.setGithubLogin(login);
        } else if (!usuario.getGithubLogin().equalsIgnoreCase(login)) {
            throw new TokensGitHubException("Has autorizado la cuenta de GitHub @" + login
                    + ", pero tu usuario está unido a @" + usuario.getGithubLogin()
                    + ". Entra en GitHub con esa cuenta y vuelve a vincular");
        }
        escribe(usuario, token);
    }

    private void escribe(Usuario usuario, TokenGitHub token) {
        usuario.setGithubToken(cifrado.cifra(token.getAcceso()));
        usuario.setGithubRefreshToken(cifrado.cifra(token.getRefresh()));
        usuario.setGithubTokenCaduca(token.getCaduca());
        usuario.setGithubRefreshCaduca(token.getRefreshCaduca());
        usuarioRepository.save(usuario);
    }

    // Desvincula: borra el token (el usuario de GitHub se queda, porque sirve para entrar)
    @Transactional
    public void borra(Long idUsuario) {
        Usuario usuario = usuario(idUsuario);
        usuario.setGithubToken(null);
        usuario.setGithubRefreshToken(null);
        usuario.setGithubTokenCaduca(null);
        usuario.setGithubRefreshCaduca(null);
        usuarioRepository.save(usuario);
    }

    // Tiene un token que sirve o que se puede renovar
    @Transactional(readOnly = true)
    public boolean estaVinculado(Long idUsuario) {
        if (!estaActivo()) {
            return false;
        }
        Usuario usuario = usuario(idUsuario);
        if (usuario.getGithubToken() == null) {
            return false;
        }
        return vigente(usuario.getGithubTokenCaduca())
                || (usuario.getGithubRefreshToken() != null && vigente(usuario.getGithubRefreshCaduca()));
    }

    // El token del usuario, renovándolo si ha caducado. Vacío si no tiene o no se puede renovar
    // (y entonces se borra: tendrá que volver a vincular).
    @Transactional(noRollbackFor = TokensGitHubException.class)
    public Optional<String> token(Long idUsuario) {
        if (!estaActivo()) {
            return Optional.empty();
        }
        Usuario usuario = usuario(idUsuario);
        if (usuario.getGithubToken() == null) {
            return Optional.empty();
        }
        if (vigente(usuario.getGithubTokenCaduca())) {
            return Optional.of(cifrado.descifra(usuario.getGithubToken()));
        }
        if (usuario.getGithubRefreshToken() == null || !vigente(usuario.getGithubRefreshCaduca())) {
            return Optional.empty();
        }
        try {
            TokenGitHub nuevo = gitHubOAuth.renuevaToken(cifrado.descifra(usuario.getGithubRefreshToken()));
            escribe(usuario, nuevo);
            return Optional.of(nuevo.getAcceso());
        } catch (OAuthException e) {
            logger.warn("No se ha podido renovar el token de GitHub del usuario {}: {}", idUsuario, e.getMessage());
            borra(idUsuario);
            return Optional.empty();
        }
    }

    private static boolean vigente(LocalDateTime caduca) {
        return caduca == null || caduca.isAfter(LocalDateTime.now().plusSeconds(MARGEN_SEGUNDOS));
    }
}
