package madstodolist.controller;

import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

import javax.servlet.http.HttpServletRequest;
import java.util.Arrays;
import java.util.stream.Collectors;

// Pone en el modelo de todas las páginas urlActual: la ruta de la página con sus filtros
// (p.ej. /equipos/1/estados?hito=2). Los enlaces a formularios la mandan como volver
// para que, al guardar o cancelar, se vuelva aquí (ver Volver).
@ControllerAdvice
public class UrlActualAdvice {

    @ModelAttribute("urlActual")
    public String urlActual(HttpServletRequest request) {
        String query = sinVolver(request.getQueryString());
        return request.getRequestURI() + (query.isEmpty() ? "" : "?" + query);
    }

    // Sin el volver de la propia página (la de un formulario), para no encadenarlos
    // p.ej. /tareas/1/editar?volver=… → /tareas/1/editar
    static String sinVolver(String query) {
        if (query == null) return "";
        return Arrays.stream(query.split("&"))
                .filter(p -> !p.isEmpty() && !p.equals("volver") && !p.startsWith("volver="))
                .collect(Collectors.joining("&"));
    }
}
