package madstodolist.dto;

import madstodolist.config.Mensajes;
import madstodolist.config.WebConfig;

import java.util.List;
import java.util.Locale;

// Una columna del tablero de reparto de un equipo: un miembro con sus tareas,
// o la columna «Sin asignar» (usuarioId null) con las tareas que no tienen responsable
public class ColumnaReparto {

    private final Long usuarioId;
    private final String nombre;
    private final String nombreCorto;
    private final String iniciales;
    private final int color;
    private final boolean tu;
    private final List<TareaData> tareas;
    // Columna de un assignee de GitHub que no es del equipo (su usuario de GitHub)
    private String githubLogin;
    // Idioma de sus textos («(tú)» y el resumen)
    private Locale idioma = WebConfig.IDIOMA_POR_DEFECTO;

    private ColumnaReparto(Long usuarioId, String nombre, String nombreCorto, String iniciales,
                           int color, boolean tu, List<TareaData> tareas) {
        this.usuarioId = usuarioId;
        this.nombre = nombre;
        this.nombreCorto = nombreCorto;
        this.iniciales = iniciales;
        this.color = color;
        this.tu = tu;
        this.tareas = tareas;
    }

    public static ColumnaReparto deMiembro(UsuarioData miembro, boolean esElUsuarioLogeado, List<TareaData> tareas) {
        return deMiembro(miembro, esElUsuarioLogeado, tareas, WebConfig.IDIOMA_POR_DEFECTO);
    }

    // Como la anterior, con los textos en el idioma indicado
    public static ColumnaReparto deMiembro(UsuarioData miembro, boolean esElUsuarioLogeado, List<TareaData> tareas,
                                           Locale idioma) {
        String nombre = miembro.getNombre() != null && !miembro.getNombre().isBlank()
                ? miembro.getNombre().trim() : miembro.getEmail();
        return new ColumnaReparto(miembro.getId(), nombre,
                AvatarMiembro.nombreCorto(miembro.getNombre(), miembro.getEmail()),
                AvatarMiembro.iniciales(miembro.getNombre(), miembro.getEmail()),
                AvatarMiembro.color(miembro.getId()), esElUsuarioLogeado, tareas).enIdioma(idioma);
    }

    // Un assignee de GitHub que no es del equipo, con las tareas en las que está
    public static ColumnaReparto deGitHub(String login, List<TareaData> tareas) {
        return deGitHub(login, tareas, WebConfig.IDIOMA_POR_DEFECTO);
    }

    // Como la anterior, con los textos en el idioma indicado
    public static ColumnaReparto deGitHub(String login, List<TareaData> tareas, Locale idioma) {
        ColumnaReparto columna = new ColumnaReparto(null, "@" + login, "@" + login,
                login.substring(0, 1).toUpperCase(java.util.Locale.ROOT), -2, false, tareas);
        columna.githubLogin = login;
        return columna.enIdioma(idioma);
    }

    public String getGithubLogin() {
        return githubLogin;
    }

    public boolean isDeGitHub() {
        return githubLogin != null;
    }

    public static ColumnaReparto sinAsignar(List<TareaData> tareas) {
        return sinAsignar(tareas, WebConfig.IDIOMA_POR_DEFECTO);
    }

    // Como la anterior, con el nombre en el idioma indicado
    public static ColumnaReparto sinAsignar(List<TareaData> tareas, Locale idioma) {
        String nombre = Mensajes.enIdioma(idioma, "responsables.sinAsignar");
        return new ColumnaReparto(null, nombre, nombre, "?", -1, false, tareas).enIdioma(idioma);
    }

    private ColumnaReparto enIdioma(Locale idioma) {
        this.idioma = idioma;
        return this;
    }

    public Long getUsuarioId() {
        return usuarioId;
    }

    public String getNombre() {
        return nombre;
    }

    // Nombre con «(tú)» detrás si es el usuario logeado
    public String getEtiqueta() {
        return tu ? Mensajes.enIdioma(idioma, "columna.tu", nombre) : nombre;
    }

    public String getNombreCorto() {
        return nombreCorto;
    }

    public String getIniciales() {
        return iniciales;
    }

    // Clase CSS del color del avatar
    public String getClaseColor() {
        if (color == -2) {
            return "avatar-github";
        }
        return color < 0 ? "avatar-sin-asignar" : "avatar-color-" + color;
    }

    public boolean isTu() {
        return tu;
    }

    public boolean isSinAsignar() {
        return usuarioId == null && githubLogin == null;
    }

    public List<TareaData> getTareas() {
        return tareas;
    }

    // «Luis Martínez: 1 tarea», para la etiqueta accesible del avatar
    public String getResumen() {
        return Columnas.resumen(idioma, getEtiqueta(), tareas.size());
    }
}
