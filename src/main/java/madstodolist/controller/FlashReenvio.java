package madstodolist.controller;

import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.servlet.support.RequestContextUtils;

import javax.servlet.http.HttpServletRequest;
import java.util.Map;

// Cuando una página redirige otra vez nada más llegar (Mis tareas y Estados, para volver a poner
// los filtros recordados), Spring ya ha consumido los atributos flash de la petición anterior:
// el aviso «Tarea creada correctamente», el de «Tarea borrada» con Deshacer… Esto los vuelve a
// poner en la nueva redirección para que la página final los siga mostrando.
final class FlashReenvio {

    private FlashReenvio() {
    }

    static void reenvia(HttpServletRequest request, RedirectAttributes redirect) {
        Map<String, ?> anteriores = RequestContextUtils.getInputFlashMap(request);
        if (anteriores != null) {
            anteriores.forEach(redirect::addFlashAttribute);
        }
    }
}
