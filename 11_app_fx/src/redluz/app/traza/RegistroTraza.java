package redluz.app.traza;

import java.util.*;

final class RegistroTraza {
    boolean activa;
    final List<Paso> pasos = new ArrayList<>();
    final Set<NodoT> bosque = new LinkedHashSet<>();

    void anotar(String archivo, String metodo, String trozo, String mensaje, NodoT... nodos) {
        if (!activa || pasos.size() >= 4000) return;
        List<NodoT> focos = Arrays.stream(nodos).filter(Objects::nonNull).toList();
        NodoT primero = focos.isEmpty() ? null : focos.getFirst();
        Foto foto = Foto.copiar(raizSplay(primero), focos, new int[]{90}, true);
        pasos.add(new Paso(archivo, metodo, trozo, mensaje, foto,
            focos.stream().map(n -> n.etiqueta).toList(), caminos(primero, 400)));
    }

    List<CaminoPreferido> caminos(NodoT nodo, int limite) {
        if (nodo == null) return List.of();
        NodoT raiz = raizSplay(nodo);
        while (raiz.padre != null) raiz = raizSplay(raiz.padre);

        var dependientes = new HashMap<NodoT, List<NodoT>>();
        for (NodoT candidato : bosque) {
            if (candidato.esRaizSplay() && candidato.padre != null)
                dependientes.computeIfAbsent(candidato.padre, ignorado -> new ArrayList<>()).add(candidato);
        }
        var caminos = new ArrayList<CaminoPreferido>();
        var pendientes = new ArrayDeque<NodoT>();
        pendientes.add(raiz);
        int total = 0;
        while (!pendientes.isEmpty()) {
            NodoT camino = pendientes.remove();
            var orden = enOrden(camino);
            total += orden.size();
            if (total > limite) return null;
            caminos.add(new CaminoPreferido(orden.stream().map(n -> n.etiqueta).toList(),
                camino.padre == null ? null : camino.padre.etiqueta));
            for (NodoT integrante : orden)
                pendientes.addAll(dependientes.getOrDefault(integrante, List.of()));
        }
        return List.copyOf(caminos);
    }

    private static NodoT raizSplay(NodoT nodo) {
        while (nodo != null && !nodo.esRaizSplay()) nodo = nodo.padre;
        return nodo;
    }

    // El XOR propaga la inversión lógica sin tocar los punteros ni las marcas.
    private record Visita(NodoT nodo, boolean invertida, boolean emitir) {}

    private static List<NodoT> enOrden(NodoT raiz) {
        var orden = new ArrayList<NodoT>();
        var pila = new ArrayDeque<Visita>();
        pila.push(new Visita(raiz, false, false));
        while (!pila.isEmpty()) {
            Visita visita = pila.pop();
            NodoT nodo = visita.nodo();
            if (visita.emitir()) {
                orden.add(nodo);
                continue;
            }
            boolean inversa = visita.invertida() ^ nodo.invertido;
            NodoT primero = inversa ? nodo.der : nodo.izq;
            NodoT ultimo = inversa ? nodo.izq : nodo.der;
            if (ultimo != null) pila.push(new Visita(ultimo, inversa, false));
            pila.push(new Visita(nodo, false, true));
            if (primero != null) pila.push(new Visita(primero, inversa, false));
        }
        return orden;
    }
}
