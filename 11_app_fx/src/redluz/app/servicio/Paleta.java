package redluz.app.servicio;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;

public final class Paleta {
    private static final Map<String, String> FIJOS = Map.of(
        "cortado", "#9CA3AF", "sinLuz", "#80808080", "xSinLuz", "#FF3B30");
    private final Map<String, String> colores = new LinkedHashMap<>();

    private Paleta() {
        colores.put("subestacion", "#FF6A00");
        colores.put("poste", "#FFD60A");
        colores.put("casa", "#9BE7FF");
        String[] sectores = {"#F6C945", "#4CC9F0", "#F472B6", "#80ED99",
            "#FF9F1C", "#B388FF", "#2DD4BF", "#FDA4AF"};
        for (int i = 0; i < sectores.length; i++) colores.put("zona" + i, sectores[i]);
    }

    public static Paleta porDefecto() { return new Paleta(); }

    public String color(String clave) { return colores.getOrDefault(clave, FIJOS.get(clave)); }

    public boolean cambiar(String clave, String hex) {
        if (!colores.containsKey(clave) || hex == null || !hex.matches("#[0-9a-fA-F]{6}([0-9a-fA-F]{2})?")) return false;
        colores.put(clave, hex.toUpperCase(Locale.ROOT));
        return true;
    }

    public void guardar(Path archivo) throws IOException {
        Files.createDirectories(archivo.toAbsolutePath().getParent());
        var propiedades = new Properties();
        propiedades.putAll(colores);
        try (var salida = Files.newOutputStream(archivo)) {
            propiedades.store(salida, "RedLuz");
        }
    }

    public static Paleta cargar(Path archivo) throws IOException {
        Paleta paleta = porDefecto();
        if (Files.notExists(archivo)) return paleta;
        var propiedades = new Properties();
        try (var entrada = Files.newInputStream(archivo)) {
            propiedades.load(entrada);
        }
        for (String clave : propiedades.stringPropertyNames()) paleta.cambiar(clave, propiedades.getProperty(clave));
        return paleta;
    }
}
