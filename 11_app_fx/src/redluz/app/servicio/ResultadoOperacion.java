package redluz.app.servicio;
import java.util.List;
import redluz.app.traza.Paso;

public final class ResultadoOperacion {
    public final String respuesta,algoritmo,complejidad;
    public final long nanos;
    public final List<Paso> pasos;
    ResultadoOperacion(String respuesta,String algoritmo,String complejidad,long nanos,List<Paso> pasos) {
        this.respuesta=respuesta; this.algoritmo=algoritmo; this.complejidad=complejidad;
        this.nanos=nanos; this.pasos=List.copyOf(pasos);
    }
}
