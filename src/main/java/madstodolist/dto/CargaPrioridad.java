package madstodolist.dto;

import madstodolist.model.PrioridadTareaEnum;

import java.util.Collection;

// Una fila de la carga del equipo: las tareas pendientes de un miembro (o las sin asignar, con
// usuario null) por prioridad. El ancho de cada parte es relativo a la fila con más pendientes.
public class CargaPrioridad {

    private final UsuarioData usuario;
    private final boolean tu;
    private final int alta;
    private final int media;
    private final int baja;
    private final int sinPrioridad;
    private int maximo;

    public CargaPrioridad(UsuarioData usuario, boolean tu, int alta, int media, int baja, int sinPrioridad) {
        this.usuario = usuario;
        this.tu = tu;
        this.alta = alta;
        this.media = media;
        this.baja = baja;
        this.sinPrioridad = sinPrioridad;
    }

    // Cuenta por prioridad las pendientes de entre esas tareas
    public static CargaPrioridad de(UsuarioData usuario, boolean tu, Collection<TareaData> tareas) {
        int alta = 0;
        int media = 0;
        int baja = 0;
        int sinPrioridad = 0;
        for (TareaData tarea : tareas) {
            if (!Graficas.pendiente(tarea)) {
                continue;
            }
            if (tarea.getPrioridad() == PrioridadTareaEnum.ALTA) {
                alta++;
            } else if (tarea.getPrioridad() == PrioridadTareaEnum.MEDIA) {
                media++;
            } else if (tarea.getPrioridad() == PrioridadTareaEnum.BAJA) {
                baja++;
            } else {
                sinPrioridad++;
            }
        }
        return new CargaPrioridad(usuario, tu, alta, media, baja, sinPrioridad);
    }

    // Pendientes de la fila más larga, para calcular los anchos
    public CargaPrioridad conMaximo(int maximo) {
        this.maximo = maximo;
        return this;
    }

    public UsuarioData getUsuario() { return usuario; }

    public boolean isTu() { return tu; }

    public boolean isSinAsignar() { return usuario == null; }

    public int getAlta() { return alta; }

    public int getMedia() { return media; }

    public int getBaja() { return baja; }

    public int getSinPrioridad() { return sinPrioridad; }

    public int getTotal() { return alta + media + baja + sinPrioridad; }

    public boolean isVacia() { return getTotal() == 0; }

    public int getMaximo() { return maximo; }

    public double getAnchoAlta() { return Graficas.ancho(alta, maximo); }

    public double getAnchoMedia() { return Graficas.ancho(media, maximo); }

    public double getAnchoBaja() { return Graficas.ancho(baja, maximo); }

    public double getAnchoSinPrioridad() { return Graficas.ancho(sinPrioridad, maximo); }

    // Colores de las prioridades (tienen contraste con texto blanco)
    public String getHexAlta() { return PrioridadTareaEnum.ALTA.getHex(); }

    public String getHexMedia() { return PrioridadTareaEnum.MEDIA.getHex(); }

    public String getHexBaja() { return PrioridadTareaEnum.BAJA.getHex(); }
}
