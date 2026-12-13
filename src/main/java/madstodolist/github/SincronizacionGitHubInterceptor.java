package madstodolist.github;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.config.Mensajes;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.web.servlet.FlashMap;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.ModelAndView;
import org.springframework.web.servlet.support.RequestContextUtils;

import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

// Engancha la sincronización con GitHub a las páginas de los equipos conectados (/equipos/{id}/…),
// sin que los controladores ni TareaService tengan que saber nada de ella:
// - Al abrir una página del equipo, trae los cambios de GitHub si hace más de un minuto.
// - Antes de cambiar una tarea sincronizada (o crear una), comprueba que el usuario tiene su
//   GitHub vinculado; si no, no deja y vuelve atrás con el error.
// - Después de cualquier cambio en el equipo, envía a GitHub las tareas que han cambiado (con el
//   token del usuario) y cierra la issue de la tarea borrada. Los avisos salen en avisoGitHub.
// La pestaña GitHub (/equipos/{id}/github/…) lo hace por su cuenta.
@Component
public class SincronizacionGitHubInterceptor implements HandlerInterceptor {

    private static final Logger logger = LoggerFactory.getLogger(SincronizacionGitHubInterceptor.class);

    private static final String ATRIBUTO_EQUIPO = SincronizacionGitHubInterceptor.class.getName() + ".equipo";
    private static final String ATRIBUTO_ISSUE_BORRADA = SincronizacionGitHubInterceptor.class.getName() + ".issueBorrada";
    private static final String ATRIBUTO_MILESTONE_BORRADO = SincronizacionGitHubInterceptor.class.getName() + ".milestoneBorrado";
    private static final String ATRIBUTO_LABEL_BORRADA = SincronizacionGitHubInterceptor.class.getName() + ".labelBorrada";

    private static final AntPathMatcher RUTAS = new AntPathMatcher();
    private static final String EQUIPO = "/equipos/{id:\\d+}";
    private static final String TAREA = "/equipos/{id:\\d+}/tareas/{idTarea:\\d+}/**";
    private static final String HITO = "/equipos/{id:\\d+}/hitos/{idHito:\\d+}/**";
    private static final String BORRAR_CATEGORIA = "/categorias/{idCategoria:\\d+}/borrar";

    @Autowired
    private SincronizacionGitHub sincronizacion;

    @Autowired
    private ManagerUserSession managerUserSession;

    // Los avisos y errores se muestran en el idioma de la petición. El motivo de un error de
    // GitHub va tal cual (viene de la sincronización)
    @Autowired
    private Mensajes mensajes;

    private static String ruta(HttpServletRequest request) {
        return request.getRequestURI().substring(request.getContextPath().length());
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) throws IOException {
        String ruta = ruta(request);
        if (RUTAS.match(BORRAR_CATEGORIA, ruta) && sincronizacion.estaActivo()) {
            // La label de una categoría de un equipo conectado se borra después en GitHub
            Long idCategoria = Long.valueOf(RUTAS.extractUriTemplateVariables(BORRAR_CATEGORIA, ruta).get("idCategoria"));
            request.setAttribute(ATRIBUTO_LABEL_BORRADA, sincronizacion.labelDeCategoria(idCategoria));
            return true;
        }
        Long idEquipo = idEquipo(ruta);
        if (idEquipo == null || ruta.startsWith("/equipos/" + idEquipo + "/github") || !sincronizacion.estaActivo()
                || !sincronizacion.estaConectado(idEquipo)) {
            return true;
        }
        Long idUsuario = managerUserSession.usuarioLogeado();
        if (idUsuario == null) {
            // El controlador ya responde que hay que iniciar sesión
            return true;
        }
        if ("GET".equals(request.getMethod())) {
            sincronizacion.sincronizaSiHaceFalta(idEquipo);
            return true;
        }

        if (ruta.startsWith("/equipos/" + idEquipo + "/tareas/")) {
            boolean puede;
            if (RUTAS.match(TAREA, ruta)) {
                Long idTarea = Long.valueOf(RUTAS.extractUriTemplateVariables(TAREA, ruta).get("idTarea"));
                puede = sincronizacion.puedeCambiar(idTarea, idUsuario);
                if (puede && ruta.endsWith("/borrar")) {
                    request.setAttribute(ATRIBUTO_ISSUE_BORRADA, sincronizacion.issueDeTarea(idTarea));
                }
            } else {
                // Crear una tarea o deshacer un borrado
                puede = sincronizacion.puedeCrear(idEquipo, idUsuario);
            }
            if (!puede) {
                vuelveConError(request, response, idEquipo);
                return false;
            }
        }
        if (ruta.startsWith("/equipos/" + idEquipo + "/hitos/")) {
            // Los hitos de un equipo conectado son milestones: hay que tener GitHub vinculado
            if (!sincronizacion.puedeCrear(idEquipo, idUsuario)) {
                vuelveConError(request, response, idEquipo);
                return false;
            }
            if (RUTAS.match(HITO, ruta) && ruta.endsWith("/borrar")) {
                Long idHito = Long.valueOf(RUTAS.extractUriTemplateVariables(HITO, ruta).get("idHito"));
                request.setAttribute(ATRIBUTO_MILESTONE_BORRADO, sincronizacion.milestoneDeHito(idHito));
            }
        }
        request.setAttribute(ATRIBUTO_EQUIPO, idEquipo);
        return true;
    }

    @Override
    public void postHandle(HttpServletRequest request, HttpServletResponse response, Object handler,
                           ModelAndView modelAndView) {
        if (response.getStatus() >= 400) {
            return;
        }
        Long idUsuario = managerUserSession.usuarioLogeado();
        Object[] label = (Object[]) request.getAttribute(ATRIBUTO_LABEL_BORRADA);
        if (label != null) {
            String aviso = sincronizacion.borraLabel((Long) label[0], (String) label[1], idUsuario);
            if (aviso != null) {
                RequestContextUtils.getOutputFlashMap(request).put("avisoGitHub", aviso);
            }
            return;
        }
        Long idEquipo = (Long) request.getAttribute(ATRIBUTO_EQUIPO);
        if (idEquipo == null) {
            return;
        }
        List<String> avisos = new ArrayList<>();
        try {
            Integer milestone = (Integer) request.getAttribute(ATRIBUTO_MILESTONE_BORRADO);
            if (milestone != null) {
                String aviso = sincronizacion.borraMilestone(idEquipo, milestone, idUsuario);
                if (aviso != null) {
                    avisos.add(aviso);
                }
            }
            Integer borrada = (Integer) request.getAttribute(ATRIBUTO_ISSUE_BORRADA);
            if (borrada != null) {
                String aviso = sincronizacion.cierraIssueBorrada(idEquipo, borrada, idUsuario);
                if (aviso != null) {
                    avisos.add(aviso);
                }
            }
            avisos.addAll(sincronizacion.enviaCambios(idEquipo, idUsuario));
        } catch (RuntimeException e) {
            logger.warn("No se han podido enviar los cambios del equipo {} a GitHub: {}", idEquipo, e.getMessage());
            avisos.add(mensajes.texto("github.error.enviarCambios", e.getMessage()));
        }
        if (!avisos.isEmpty()) {
            FlashMap flash = RequestContextUtils.getOutputFlashMap(request);
            flash.put("avisoGitHub", String.join(". ", avisos));
        }
    }

    private static Long idEquipo(String ruta) {
        for (String patron : new String[]{EQUIPO, EQUIPO + "/**"}) {
            if (RUTAS.match(patron, ruta)) {
                Map<String, String> variables = RUTAS.extractUriTemplateVariables(patron, ruta);
                return Long.valueOf(variables.get("id"));
            }
        }
        return null;
    }

    // Vuelve a la página del equipo de la que venía (o a la ficha del equipo) con el error
    private void vuelveConError(HttpServletRequest request, HttpServletResponse response, Long idEquipo)
            throws IOException {
        String destino = request.getContextPath() + "/equipos/" + idEquipo;
        String referer = request.getHeader("Referer");
        if (referer != null) {
            try {
                URI uri = URI.create(referer);
                String path = uri.getRawPath();
                if (path != null && path.startsWith(request.getContextPath() + "/equipos/" + idEquipo)) {
                    destino = path + (uri.getRawQuery() == null ? "" : "?" + uri.getRawQuery());
                }
            } catch (IllegalArgumentException e) {
                // Referer mal formado: a la ficha del equipo
            }
        }
        FlashMap flash = RequestContextUtils.getOutputFlashMap(request);
        flash.put("error", mensajes.texto("github.noVinculado"));
        RequestContextUtils.saveOutputFlashMap(destino, request, response);
        response.sendRedirect(destino);
    }
}
