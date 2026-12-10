package redluz.app.traza;
import java.util.List;

public final class Paso {
    public final String archivo,metodo,trozo,mensaje;
    public final Foto foto;
    public final List<String> foco;
    public final List<CaminoPreferido> caminos;
    Paso(String archivo,String metodo,String trozo,String mensaje,Foto foto,List<String> foco,
         List<CaminoPreferido> caminos) {
        this.caminos = caminos;
        this.archivo=archivo; this.metodo=metodo; this.trozo=trozo;
        this.mensaje=mensaje; this.foto=foto; this.foco=List.copyOf(foco);
    }
}
