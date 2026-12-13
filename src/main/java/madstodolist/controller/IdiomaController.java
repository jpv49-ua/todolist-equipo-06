package madstodolist.controller;

import madstodolist.config.WebConfig;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.servlet.LocaleResolver;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;

// Selector de idioma ES · EN del menú, del login y del registro (fragmento selectorIdioma)
@Controller
public class IdiomaController {

    @Autowired
    private LocaleResolver localeResolver;

    // Cambia el idioma (cookie «idioma», ver WebConfig) y vuelve a la página en la que estaba el
    // usuario. Con un código que no es un idioma disponible no cambia nada.
    @GetMapping("/idioma/{codigo}")
    public String cambiarIdioma(@PathVariable String codigo, HttpServletRequest request, HttpServletResponse response) {
        if (WebConfig.esIdiomaDisponible(codigo)) {
            localeResolver.setLocale(request, response, new Locale(codigo));
        }
        return "redirect:" + paginaAnterior(request);
    }

    // Ruta (dentro de la app) de la página de la que viene la petición, según la cabecera Referer.
    // Solo si es de esta misma aplicación: si es de otra web, falta o está mal formada, el inicio.
    // Se devuelve solo la ruta y la query, nunca un host, así que no se puede redirigir fuera.
    static String paginaAnterior(HttpServletRequest request) {
        String referer = request.getHeader("Referer");
        if (referer == null) {
            return "/";
        }
        URI uri;
        try {
            uri = new URI(referer);
        } catch (URISyntaxException e) {
            return "/";
        }
        // No se compara el puerto: detrás de un proxy el servidor no ve el mismo que el navegador
        if (uri.getHost() == null || !uri.getHost().equalsIgnoreCase(request.getServerName())) {
            return "/";
        }
        String ruta = uri.getRawPath();
        String contexto = request.getContextPath();
        if (ruta == null || !ruta.startsWith(contexto + "/")) {
            return "/";
        }
        // La redirección «redirect:/...» ya añade el contexto de la aplicación
        ruta = ruta.substring(contexto.length());
        if (ruta.startsWith("//")) {
            return "/";
        }
        return uri.getRawQuery() == null ? ruta : ruta + "?" + uri.getRawQuery();
    }
}
