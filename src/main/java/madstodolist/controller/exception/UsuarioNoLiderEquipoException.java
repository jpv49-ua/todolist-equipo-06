package madstodolist.controller.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

@ResponseStatus(value = HttpStatus.UNAUTHORIZED, reason = "No eres el líder de este equipo")
public class UsuarioNoLiderEquipoException extends RuntimeException {
}