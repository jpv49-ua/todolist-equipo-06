package madstodolist.dto;

import java.util.List;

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
        String nombre = miembro.getNombre() != null && !miembro.getNombre().isBlank()
                ? miembro.getNombre().trim() : miembro.getEmail();
        return new ColumnaReparto(miembro.getId(), nombre,
                AvatarMiembro.nombreCorto(miembro.getNombre(), miembro.getEmail()),
                AvatarMiembro.iniciales(miembro.getNombre(), miembro.getEmail()),
                AvatarMiembro.color(miembro.getId()), esElUsuarioLogeado, tareas);
    }

    // Un assignee de GitHub que no es del equipo, con las tareas en las que está
    public static ColumnaReparto deGitHub(String login, List<TareaData> tareas) {
        ColumnaReparto columna = new ColumnaReparto(null, "@" + login, "@" + login,
                login.substring(0, 1).toUpperCase(java.util.Locale.ROOT), -2, false, tareas);
        columna.githubLogin = login;
        return columna;
    }

    public String getGithubLogin() {
        return githubLogin;
    }

    public boolean isDeGitHub() {
        return githubLogin != null;
    }

    public static ColumnaReparto sinAsignar(List<TareaData> tareas) {
        return new ColumnaReparto(null, "Sin asignar", "Sin asignar", "?", -1, false, tareas);
    }

    public Long getUsuarioId() {
        return usuarioId;
    }

    public String getNombre() {
        return nombre;
    }

    // Nombre con «(tú)» detrás si es el usuario logeado
    public String getEtiqueta() {
        return tu ? nombre + " (tú)" : nombre;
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
        int n = tareas.size();
        return getEtiqueta() + ": " + n + (n == 1 ? " tarea" : " tareas");
    }
}
