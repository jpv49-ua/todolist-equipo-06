package madstodolist.github;

import java.util.List;

// Lo que se envía a GitHub al crear o cambiar una issue. Lo que es null no se envía (no cambia).
public class DatosIssue {

    private final String titulo;
    private final String cuerpo;
    private final Boolean abierta;
    // completed o not_planned, al cerrarla
    private final String motivoCierre;
    private final List<String> assignees;
    private final List<String> labels;

    public DatosIssue(String titulo, String cuerpo, Boolean abierta, String motivoCierre,
                      List<String> assignees, List<String> labels) {
        this.titulo = titulo;
        this.cuerpo = cuerpo;
        this.abierta = abierta;
        this.motivoCierre = motivoCierre;
        this.assignees = assignees;
        this.labels = labels;
    }

    // Solo cerrarla, con ese motivo
    public static DatosIssue cierre(String motivo) {
        return new DatosIssue(null, null, false, motivo, null, null);
    }

    public String getTitulo() { return titulo; }

    public String getCuerpo() { return cuerpo; }

    public Boolean getAbierta() { return abierta; }

    public String getMotivoCierre() { return motivoCierre; }

    public List<String> getAssignees() { return assignees; }

    public List<String> getLabels() { return labels; }
}
