package madstodolist.controller;

import madstodolist.config.Mensajes;
import madstodolist.service.TareaServiceException;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.function.Supplier;

// Respuestas de los cambios pequeños que la página envía con fetch (cabecera X-Requested-With) y
// que también funcionan sin JavaScript, con un formulario normal. Las usan TareaController y
// EquipoController para las tareas personales y las de equipo.
final class RespuestaFetch {

    private static final MediaType TEXTO = new MediaType("text", "plain", java.nio.charset.StandardCharsets.UTF_8);

    private RespuestaFetch() {
    }

    // Marcar una subtarea: con fetch, 204 sin cuerpo; sin JavaScript, vuelve al detalle de la
    // tarea conservando su «volver»
    static Object subtarea(String conFetch, String urlDetalle, String volver) {
        if (conFetch != null) {
            return ResponseEntity.noContent().build();
        }
        UriComponentsBuilder url = UriComponentsBuilder.fromPath(urlDetalle);
        if (volver != null && !volver.isBlank()) {
            url.queryParam("volver", Volver.seguro(volver, urlDetalle));
        }
        return "redirect:" + url.build().toUriString();
    }

    // Cambiar el título en la lista: con fetch, 200 con el título guardado o 400 con el motivo
    // (vacío, demasiado largo); sin JavaScript, vuelve a la lista con el aviso correspondiente
    static Object titulo(String conFetch, Supplier<String> cambia, String volver, String porDefecto,
                         Mensajes mensajes, RedirectAttributes flash) {
        try {
            String guardado = cambia.get();
            if (conFetch != null) {
                return ResponseEntity.ok().contentType(TEXTO).body(guardado);
            }
            flash.addFlashAttribute("mensaje", mensajes.texto("titulo.cambiado"));
        } catch (TareaServiceException e) {
            if (conFetch != null) {
                return ResponseEntity.badRequest().contentType(TEXTO).body(mensajes.error(e));
            }
            flash.addFlashAttribute("error", mensajes.error(e));
        }
        return Volver.redirige(volver, porDefecto);
    }
}
