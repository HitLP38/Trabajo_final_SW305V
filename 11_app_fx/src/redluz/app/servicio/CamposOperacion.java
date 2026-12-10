package redluz.app.servicio;

import java.util.List;

/** Etiquetas visibles de los campos, en el orden del formulario. */
public final class CamposOperacion {
    private CamposOperacion() {}

    public static List<String> etiquetas(String op) {
        return switch (op) {
            case "CONECTAR" -> List.of("Origen", "Destino", "km");
            case "CORTAR" -> List.of("Origen", "Destino");
            case "LUZ", "RUTA" -> List.of("Nodo");
            case "ZONA" -> List.of("Nodo A", "Nodo B");
            case "NODO" -> List.of("Id", "Tipo");
            default -> List.of();
        };
    }
}
