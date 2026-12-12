package madstodolist.controller;

import madstodolist.github.TokensGitHub;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

// Si la cuenta del usuario está conectada con GitHub (la sincronización de Cuenta), para el aviso
// del panel izquierdo (las plantillas lo piden como @estadoGitHub)
@Component("estadoGitHub")
public class EstadoGitHub {

    @Autowired
    private TokensGitHub tokensGitHub;

    // Si no se puede saber (por ejemplo, el usuario ya no existe), no se muestra nada
    public boolean vinculado(Long idUsuario) {
        try {
            return idUsuario != null && tokensGitHub.estaVinculado(idUsuario);
        } catch (RuntimeException e) {
            return false;
        }
    }
}
