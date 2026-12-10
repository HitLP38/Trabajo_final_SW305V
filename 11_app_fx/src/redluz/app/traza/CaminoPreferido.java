package redluz.app.traza;

import java.util.List;

public final class CaminoPreferido {
    public final List<String> nodos;
    public final String pathParent;

    CaminoPreferido(List<String> nodos, String pathParent) {
        this.nodos = List.copyOf(nodos);
        this.pathParent = pathParent;
    }
}
