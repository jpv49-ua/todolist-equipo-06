package madstodolist.controller;

import madstodolist.authentication.ManagerUserSession;
import madstodolist.config.Mensajes;
import madstodolist.controller.exception.EquipoNotFoundException;
import madstodolist.controller.exception.TareaNotFoundException;
import madstodolist.controller.exception.UsuarioNoLogeadoException;
import madstodolist.controller.exception.UsuarioNoMiembroEquipoException;
import madstodolist.dto.EquipoData;
import madstodolist.dto.TareaData;
import madstodolist.dto.UsuarioData;
import madstodolist.github.CampoGitHub;
import madstodolist.github.ProyectoGitHub;
import madstodolist.github.SincronizacionGitHub;
import madstodolist.github.TableroGitHub;
import madstodolist.github.SincronizacionGitHubException;
import madstodolist.github.TokensGitHub;
import madstodolist.controller.exception.HitoNotFoundException;
import madstodolist.dto.HitoData;
import madstodolist.model.PrioridadTareaEnum;
import madstodolist.service.EquipoService;
import madstodolist.service.HitoService;
import madstodolist.service.EquipoServiceException;
import madstodolist.service.TareaService;
import madstodolist.service.UsuarioService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

// Pestaña GitHub del equipo: conectar el equipo a un repositorio, sincronizar ahora, desconectar
// y subir a GitHub las tareas que solo están en la app. Cualquier miembro puede hacerlo (para
// conectar, además, con su GitHub vinculado y permiso de escritura en el repositorio).
// Sin la sincronización configurada (APP_CLAVE_CIFRADO), estas rutas dan 404.
@Controller
public class GitHubEquipoController {

    @Autowired
    ManagerUserSession managerUserSession;

    @Autowired
    UsuarioService usuarioService;

    @Autowired
    EquipoService equipoService;

    @Autowired
    TareaService tareaService;

    @Autowired
    TokensGitHub tokensGitHub;

    @Autowired
    HitoService hitoService;

    @Autowired
    SincronizacionGitHub sincronizacion;

    // Los avisos de la app salen en el idioma de la petición; los errores de la sincronización
    // (SincronizacionGitHubException), en español: ver «Qué no se traduce» en el README
    @Autowired
    Mensajes mensajes;

    private UsuarioData comprobarMiembro(Long idEquipo, Model model) {
        if (!sincronizacion.estaActivo()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "La sincronización con GitHub no está configurada");
        }
        Long idUsuario = managerUserSession.usuarioLogeado();
        UsuarioData usuario = idUsuario == null ? null : usuarioService.findById(idUsuario);
        if (usuario == null) {
            throw new UsuarioNoLogeadoException();
        }
        EquipoData equipo;
        try {
            equipo = equipoService.recuperarEquipo(idEquipo);
        } catch (EquipoServiceException e) {
            throw new EquipoNotFoundException();
        }
        if (equipo == null) {
            throw new EquipoNotFoundException();
        }
        if (!equipoService.esMiembroDeEquipo(idEquipo, usuario.getId())) {
            throw new UsuarioNoMiembroEquipoException();
        }
        if (model != null) {
            model.addAttribute("usuario", usuario);
            model.addAttribute("logeado", true);
            model.addAttribute("equipo", equipo);
        }
        return usuario;
    }

    // Nombre con el que se muestra una opción del campo de la prioridad del tablero, diciendo a qué
    // prioridad corresponde («P0» → «Alta (P0)»), con la prioridad en el idioma de la petición. En
    // español es SincronizacionGitHub.nombreOpcionPrioridad; el nombre de la opción no se traduce.
    private String nombreOpcionPrioridad(String nombre) {
        String enEspanyol = SincronizacionGitHub.nombreOpcionPrioridad(nombre);
        for (PrioridadTareaEnum prioridad : PrioridadTareaEnum.values()) {
            String descripcion = prioridad.getDescripcion();
            boolean corresponde = enEspanyol.equals(descripcion + " (" + nombre + ")")
                    || (enEspanyol.equals(nombre) && nombre.toLowerCase().endsWith(descripcion.toLowerCase()));
            if (corresponde) {
                String traducida = mensajes.texto("enum.PrioridadTareaEnum." + prioridad.name());
                return nombre.toLowerCase().endsWith(traducida.toLowerCase()) ? nombre : traducida + " (" + nombre + ")";
            }
        }
        return nombre;
    }

    private static String volver(Long idEquipo) {
        return "redirect:/equipos/" + idEquipo + "/github";
    }

    // Las acciones del tablero vuelven a su sección (#tablero), con el mensaje allí, junto a sus
    // botones (mensajeTablero / errorTablero), en vez de arriba del todo, lejos de donde se pulsó
    private static String volverAlTablero(Long idEquipo) {
        return "redirect:/equipos/" + idEquipo + "/github#tablero";
    }

    @GetMapping("/equipos/{id}/github")
    public String github(@PathVariable("id") Long idEquipo, Model model) {
        UsuarioData usuario = comprobarMiembro(idEquipo, model);
        EquipoData equipo = (EquipoData) model.getAttribute("equipo");
        boolean vinculado = tokensGitHub.estaVinculado(usuario.getId());
        model.addAttribute("vinculado", vinculado);
        if (equipo.getGithubRepo() == null) {
            if (vinculado) {
                try {
                    model.addAttribute("repos", sincronizacion.reposDelUsuario(usuario.getId()));
                } catch (SincronizacionGitHubException e) {
                    model.addAttribute("errorRepos", e.getMessage());
                }
            }
        } else {
            model.addAttribute("numSincronizadas", sincronizacion.tareasSincronizadas(idEquipo));
            TableroGitHub tablero = sincronizacion.tablero(idEquipo);
            if (tablero == null) {
                model.addAttribute("tablerosSugeridos", sincronizacion.tablerosSugeridos(idEquipo, usuario.getId()));
            } else {
                model.addAttribute("tablero", tablero);
                try {
                    ProyectoGitHub proyecto = sincronizacion.proyectoDelEquipo(idEquipo, usuario.getId());
                    model.addAttribute("proyecto", proyecto);
                    model.addAttribute("campoEstado", proyecto.campo(String.valueOf(tablero.getCampoEstado())));
                    CampoGitHub campoPrioridad = proyecto.campo(String.valueOf(tablero.getCampoPrioridad()));
                    model.addAttribute("campoPrioridad", campoPrioridad);
                    if (campoPrioridad != null) {
                        // Las opciones se muestran diciendo a qué prioridad corresponden («Alta (P0)»)
                        Map<String, String> nombresPrioridad = new LinkedHashMap<>();
                        campoPrioridad.getOpciones().keySet().forEach(nombre ->
                                nombresPrioridad.put(nombre, nombreOpcionPrioridad(nombre)));
                        model.addAttribute("nombresPrioridad", nombresPrioridad);
                    }
                } catch (SincronizacionGitHubException e) {
                    model.addAttribute("errorProyecto", e.getMessage());
                }
            }
        }
        return "githubEquipo";
    }

    @PostMapping("/equipos/{id}/github/conectar")
    public String conectar(@PathVariable("id") Long idEquipo, @RequestParam String repo, RedirectAttributes flash) {
        UsuarioData usuario = comprobarMiembro(idEquipo, null);
        try {
            sincronizacion.conecta(idEquipo, repo, usuario.getId());
            EquipoData equipo = equipoService.recuperarEquipo(idEquipo);
            int importadas = sincronizacion.tareasSincronizadas(idEquipo);
            flash.addFlashAttribute("mensaje", mensajes.texto(importadas == 1 ? "githubEquipo.aviso.conectado.una"
                    : "githubEquipo.aviso.conectado.varias", equipo.getGithubRepo(), String.valueOf(importadas)));
        } catch (SincronizacionGitHubException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return volver(idEquipo);
    }

    @PostMapping("/equipos/{id}/github/sincronizar")
    public String sincronizar(@PathVariable("id") Long idEquipo, RedirectAttributes flash) {
        comprobarMiembro(idEquipo, null);
        try {
            List<String> avisos = sincronizacion.sincronizaEquipo(idEquipo);
            flash.addFlashAttribute("mensaje", mensajes.texto("githubEquipo.aviso.sincronizado"));
            if (!avisos.isEmpty()) {
                flash.addFlashAttribute("avisoGitHub", String.join(". ", avisos));
            }
        } catch (SincronizacionGitHubException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return volver(idEquipo);
    }

    // Tablero de GitHub Projects: se ponen su dirección y se emparejan sus campos por nombre
    @PostMapping("/equipos/{id}/github/tablero")
    public String ponerTablero(@PathVariable("id") Long idEquipo, @RequestParam String url, RedirectAttributes flash) {
        UsuarioData usuario = comprobarMiembro(idEquipo, null);
        try {
            ProyectoGitHub proyecto = sincronizacion.ponTablero(idEquipo, url, usuario.getId());
            flash.addFlashAttribute("mensajeTablero", mensajes.texto("githubEquipo.aviso.tableroPuesto", proyecto.getTitulo()));
        } catch (SincronizacionGitHubException e) {
            flash.addFlashAttribute("errorTablero", e.getMessage());
        }
        return volverAlTablero(idEquipo);
    }

    @PostMapping("/equipos/{id}/github/tablero/campos")
    public String elegirCampos(@PathVariable("id") Long idEquipo, @ModelAttribute TableroGitHub campos,
                               RedirectAttributes flash) {
        UsuarioData usuario = comprobarMiembro(idEquipo, null);
        try {
            sincronizacion.eligeCampos(idEquipo, campos, usuario.getId());
            flash.addFlashAttribute("mensajeTablero", mensajes.texto("githubEquipo.aviso.camposGuardados"));
        } catch (SincronizacionGitHubException e) {
            flash.addFlashAttribute("errorTablero", e.getMessage());
        }
        return volverAlTablero(idEquipo);
    }

    @PostMapping("/equipos/{id}/github/tablero/quitar")
    public String quitarTablero(@PathVariable("id") Long idEquipo, RedirectAttributes flash) {
        UsuarioData usuario = comprobarMiembro(idEquipo, null);
        try {
            sincronizacion.quitaTablero(idEquipo, usuario.getId());
            flash.addFlashAttribute("mensajeTablero", mensajes.texto("githubEquipo.aviso.tableroQuitado"));
        } catch (SincronizacionGitHubException e) {
            flash.addFlashAttribute("errorTablero", e.getMessage());
        }
        return volverAlTablero(idEquipo);
    }

    // Confirmación: cuántas tareas se borrarán
    @GetMapping("/equipos/{id}/github/desconectar")
    public String confirmarDesconectar(@PathVariable("id") Long idEquipo, Model model) {
        comprobarMiembro(idEquipo, model);
        if (((EquipoData) model.getAttribute("equipo")).getGithubRepo() == null) {
            return volver(idEquipo);
        }
        model.addAttribute("numSincronizadas", sincronizacion.tareasSincronizadas(idEquipo));
        return "desconectarGitHub";
    }

    @PostMapping("/equipos/{id}/github/desconectar")
    public String desconectar(@PathVariable("id") Long idEquipo, RedirectAttributes flash) {
        UsuarioData usuario = comprobarMiembro(idEquipo, null);
        try {
            sincronizacion.desconecta(idEquipo, usuario.getId());
            flash.addFlashAttribute("mensaje", mensajes.texto("githubEquipo.aviso.desconectado"));
        } catch (SincronizacionGitHubException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return volver(idEquipo);
    }

    // «Subir a GitHub» un hito del equipo que solo está en la app
    @PostMapping("/equipos/{id}/github/subir-hito/{idHito}")
    public String subirHito(@PathVariable("id") Long idEquipo, @PathVariable("idHito") Long idHito,
                            RedirectAttributes flash) {
        UsuarioData usuario = comprobarMiembro(idEquipo, null);
        HitoData hito;
        try {
            hito = hitoService.findById(idHito);
        } catch (RuntimeException e) {
            hito = null;
        }
        if (hito == null || !idEquipo.equals(hito.getEquipoId())) {
            throw new HitoNotFoundException();
        }
        try {
            int numero = sincronizacion.subeHito(idHito, usuario.getId());
            flash.addFlashAttribute("mensaje", mensajes.texto("githubEquipo.aviso.hitoSubido", hito.getNombre(), String.valueOf(numero)));
        } catch (SincronizacionGitHubException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/equipos/" + idEquipo + "/hitos";
    }

    // «Subir a GitHub» una tarea del equipo que solo está en la app
    @PostMapping("/equipos/{id}/github/subir/{idTarea}")
    public String subir(@PathVariable("id") Long idEquipo, @PathVariable("idTarea") Long idTarea,
                        @RequestParam(value="volver", required=false) String volver,
                        RedirectAttributes flash) {
        UsuarioData usuario = comprobarMiembro(idEquipo, null);
        TareaData tarea = tareaService.findById(idTarea);
        if (tarea == null || !idEquipo.equals(tarea.getEquipoId())) {
            throw new TareaNotFoundException();
        }
        try {
            int numero = sincronizacion.subeTarea(idTarea, usuario.getId());
            flash.addFlashAttribute("mensaje", mensajes.texto("githubEquipo.aviso.tareaSubida", tarea.getTitulo(), String.valueOf(numero)));
        } catch (SincronizacionGitHubException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return Volver.redirige(volver, "/equipos/" + idEquipo);
    }
}
