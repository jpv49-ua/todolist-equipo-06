package madstodolist.controller;

import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

import javax.servlet.http.HttpServletRequest;

// Pone en el modelo de todas las páginas urlActual: la ruta de la página con sus filtros
// (p.ej. /equipos/1/estados?hito=2). Los enlaces a formularios la mandan como volver
// para que, al guardar o cancelar, se vuelva aquí (ver Volver).
@ControllerAdvice
public class UrlActualAdvice {

    @ModelAttribute("urlActual")
    public String urlActual(HttpServletRequest request) {
        String query = request.getQueryString();
        return request.getRequestURI() + (query == null || query.isEmpty() ? "" : "?" + query);
    }
}
