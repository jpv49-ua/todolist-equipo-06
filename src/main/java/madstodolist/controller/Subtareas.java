package madstodolist.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.util.UriComponentsBuilder;

// Respuesta común al marcar una subtarea (TareaController y EquipoController): con fetch, 204 sin
// cuerpo; sin JavaScript, vuelve al detalle de la tarea conservando su «volver»
final class Subtareas {

    private Subtareas() {
    }

    static Object respuesta(String conFetch, String urlDetalle, String volver) {
        if (conFetch != null) {
            return ResponseEntity.noContent().build();
        }
        UriComponentsBuilder url = UriComponentsBuilder.fromPath(urlDetalle);
        if (volver != null && !volver.isBlank()) {
            url.queryParam("volver", Volver.seguro(volver, urlDetalle));
        }
        return "redirect:" + url.build().toUriString();
    }
}
