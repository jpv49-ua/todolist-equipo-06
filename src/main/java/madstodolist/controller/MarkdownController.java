package madstodolist.controller;

import madstodolist.config.Mensajes;
import madstodolist.authentication.ManagerUserSession;
import madstodolist.controller.exception.UsuarioNoLogeadoException;
import madstodolist.service.Textos;
import madstodolist.service.UsuarioService;
import madstodolist.vista.Markdown;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

// Vista previa de las descripciones: las pestañas «Escribir / Vista previa» de los campos de
// descripción (interfaz.js) envían el texto y pintan el HTML que devuelve, convertido con el
// mismo Markdown que la descripción guardada (que escapa el HTML que venga en el texto).
// Solo para usuarios logeados, y con el mismo límite que la descripción.
@RestController
public class MarkdownController {

    @Autowired
    ManagerUserSession managerUserSession;

    @Autowired
    UsuarioService usuarioService;

    @Autowired
    Markdown markdown;

    @Autowired
    Mensajes mensajes;

    @PostMapping(value = "/markdown/vista-previa", produces = MediaType.TEXT_HTML_VALUE + ";charset=UTF-8")
    public ResponseEntity<String> vistaPrevia(@RequestParam(value = "texto", defaultValue = "") String texto) {
        Long idUsuario = managerUserSession.usuarioLogeado();
        if (idUsuario == null || usuarioService.findById(idUsuario) == null) {
            throw new UsuarioNoLogeadoException();
        }
        if (Textos.excede(texto, Textos.MAX_DESCRIPCION)) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                    .body(mensajes.texto("textos.descripcionLarga", String.valueOf(Textos.MAX_DESCRIPCION)));
        }
        return ResponseEntity.ok(markdown.html(texto));
    }
}
