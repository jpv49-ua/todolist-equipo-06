package madstodolist.github;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

// Issue de GitHub tal como la devuelve la API. Las fechas, en la hora local del servidor.
// Los métodos sin get (cuerpo, cerrada, assignees...) la rellenan y devuelven la misma issue.
public class IssueGitHub {

    private final int numero;
    private final String titulo;
    private String cuerpo;
    private boolean abierta = true;
    // completed o not_planned (solo si está cerrada)
    private String motivoCierre;
    private LocalDateTime cerradaEn;
    private String autor;
    private List<String> assignees = new ArrayList<>();
    private List<String> labels = new ArrayList<>();
    private LocalDateTime creadaEn;
    private LocalDateTime actualizadaEn;
    // Id global de la issue (node_id), para añadirla a un tablero
    private String nodo;
    // Número de su milestone (null: sin milestone)
    private Integer milestone;

    public IssueGitHub(int numero, String titulo) {
        this.numero = numero;
        this.titulo = titulo;
    }

    public IssueGitHub cuerpo(String cuerpo) { this.cuerpo = cuerpo; return this; }

    public IssueGitHub cerrada(String motivo, LocalDateTime cuando) {
        this.abierta = false;
        this.motivoCierre = motivo;
        this.cerradaEn = cuando;
        return this;
    }

    public IssueGitHub autor(String autor) { this.autor = autor; return this; }

    public IssueGitHub assignees(String... assignees) { return assignees(Arrays.asList(assignees)); }

    public IssueGitHub assignees(List<String> assignees) { this.assignees = new ArrayList<>(assignees); return this; }

    public IssueGitHub labels(String... labels) { return labels(Arrays.asList(labels)); }

    public IssueGitHub labels(List<String> labels) { this.labels = new ArrayList<>(labels); return this; }

    public IssueGitHub creada(LocalDateTime creadaEn) { this.creadaEn = creadaEn; return this; }

    public IssueGitHub actualizada(LocalDateTime actualizadaEn) { this.actualizadaEn = actualizadaEn; return this; }

    public IssueGitHub nodo(String nodo) { this.nodo = nodo; return this; }

    public String getNodo() { return nodo; }

    public IssueGitHub milestone(Integer milestone) { this.milestone = milestone; return this; }

    public Integer getMilestone() { return milestone; }

    public int getNumero() { return numero; }

    public String getTitulo() { return titulo; }

    public String getCuerpo() { return cuerpo; }

    public boolean isAbierta() { return abierta; }

    public String getMotivoCierre() { return motivoCierre; }

    public LocalDateTime getCerradaEn() { return cerradaEn; }

    public String getAutor() { return autor; }

    public List<String> getAssignees() { return assignees; }

    public List<String> getLabels() { return labels; }

    public LocalDateTime getCreadaEn() { return creadaEn; }

    public LocalDateTime getActualizadaEn() { return actualizadaEn; }
}
