package redluz.app.servicio;
import java.util.List;

public final class VistaPrevia {
    public final List<String> afectados;
    VistaPrevia(List<String> afectados) { this.afectados=List.copyOf(afectados); }
}
