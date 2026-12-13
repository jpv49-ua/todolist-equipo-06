package madstodolist.controller;

import madstodolist.config.Mensajes;
import madstodolist.authentication.ManagerUserSession;
import madstodolist.controller.exception.UsuarioNoLogeadoException;
import madstodolist.dto.EquipoData;
import madstodolist.dto.TareaData;
import madstodolist.dto.UsuarioData;
import madstodolist.model.EstadoTareaEnum;
import madstodolist.service.EquipoService;
import madstodolist.service.TareaService;
import madstodolist.service.Textos;
import madstodolist.service.UsuarioService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// Paleta Ctrl/⌘+K (paleta.js): busca el texto, sin distinguir mayúsculas ni tildes, en las páginas
// principales, en los equipos del usuario y en sus tareas (personales y de esos equipos), y devuelve
// como mucho MAXIMO resultados en ese orden; las tareas pendientes antes que las hechas o descartadas.
// Sin texto, solo las páginas. Cada resultado: tipo (pagina, equipo o tarea), titulo, detalle y url.
@RestController
public class PaletaController {

    static final int MAXIMO = 20;

    @Autowired private ManagerUserSession managerUserSession;
    @Autowired private UsuarioService usuarioService;
    @Autowired private EquipoService equipoService;
    @Autowired private TareaService tareaService;
    @Autowired private Mensajes mensajes;

    @GetMapping("/buscar.json")
    public List<Map<String, String>> busca(@RequestParam(value = "q", required = false) String q) {
        Long idUsuario = managerUserSession.usuarioLogeado();
        UsuarioData usuario = idUsuario == null ? null : usuarioService.findById(idUsuario);
        if (usuario == null) {
            throw new UsuarioNoLogeadoException();
        }
        String texto = q == null ? "" : Textos.normaliza(q.trim());
        List<Map<String, String>> resultados = new ArrayList<>();

        for (String[] pagina : paginas(usuario)) {
            if (Textos.normaliza(pagina[0]).contains(texto)) {
                resultados.add(resultado("pagina", pagina[0], pagina[1], pagina[2]));
            }
        }
        if (texto.isEmpty()) {
            return resultados;
        }

        List<EquipoData> equipos = equipoService.equiposUsuario(idUsuario);
        List<TareaData> tareas = new ArrayList<>(tareaService.allTareasUsuario(idUsuario));
        for (EquipoData equipo : equipos) {
            if (Textos.normaliza(equipo.getNombre()).contains(texto)) {
                resultados.add(resultado("equipo", equipo.getNombre(), mensajes.texto("paleta.equipo"), "/equipos/" + equipo.getId() + "/estados"));
            }
            tareas.addAll(tareaService.allTareasEquipo(equipo.getId()));
        }
        tareas.stream()
                .filter(t -> TareaService.coincideTexto(t, q))
                .sorted(Comparator.comparing(PaletaController::terminada).thenComparing(TareaData::getId))
                .forEach(t -> resultados.add(resultado("tarea", t.getTitulo(), detalle(t), url(t))));

        return resultados.size() > MAXIMO ? resultados.subList(0, MAXIMO) : resultados;
    }

    // Título, detalle y URL de las páginas a las que se salta desde la paleta
    // (nombres en el idioma de la página)
    private List<String[]> paginas(UsuarioData usuario) {
        String base = "/usuarios/" + usuario.getId();
        String pagina = mensajes.texto("paleta.pagina");
        List<String[]> paginas = new ArrayList<>(List.of(
                new String[]{mensajes.texto("hoy.titulo"), mensajes.texto("paleta.hoyDetalle"), base + "/hoy"},
                new String[]{mensajes.texto("lista.encabezado"), pagina, base + "/tareas"},
                new String[]{mensajes.texto("menu.destacadas"), pagina, base + "/tareas?destacadas=true&vista=destacadas"},
                new String[]{mensajes.texto("menu.calendario"), pagina, base + "/calendario"},
                new String[]{mensajes.texto("menu.equipos"), pagina, "/equipos"},
                new String[]{mensajes.texto("menu.misCategorias"), pagina, base + "/categorias"},
                new String[]{mensajes.texto("menu.cuenta"), pagina, "/cuenta"}));
        if (usuario.isAdmin()) {
            paginas.add(new String[]{mensajes.texto("menu.usuarios"), pagina, "/registrados"});
        }
        return paginas;
    }

    private static boolean terminada(TareaData tarea) {
        return tarea.getEstado() == EstadoTareaEnum.DONE || tarea.getEstado() == EstadoTareaEnum.DESCARTADA;
    }

    private String detalle(TareaData tarea) {
        String donde = tarea.getEquipoId() != null ? tarea.getEquipoNombre() : mensajes.texto("lista.encabezado");
        return tarea.getEstado() != null
                ? donde + " · " + mensajes.texto("enum.EstadoTareaEnum." + tarea.getEstado().name()) : donde;
    }

    private static String url(TareaData tarea) {
        return tarea.getEquipoId() != null
                ? "/equipos/" + tarea.getEquipoId() + "/tareas/" + tarea.getId()
                : "/tareas/" + tarea.getId();
    }

    private static Map<String, String> resultado(String tipo, String titulo, String detalle, String url) {
        Map<String, String> r = new LinkedHashMap<>();
        r.put("tipo", tipo);
        r.put("titulo", titulo);
        r.put("detalle", detalle);
        r.put("url", url);
        return r;
    }
}
