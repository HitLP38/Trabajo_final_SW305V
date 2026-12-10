package redluz.app.ui;

import javafx.geometry.Point2D;
import javafx.scene.canvas.Canvas;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.TextAlignment;
import redluz.app.traza.CaminoPreferido;

import java.util.*;

final class ArbolReal extends Region {
    private static final String[] COLORES = {
        "#55DBCB", "#FFCC70", "#80B5FF", "#EE96FF", "#FF9A9A", "#B7E883", "#FFB076", "#8DE4FF"
    };
    private record Enlace(String nodo, Color color) {}
    private final Canvas canvas = new Canvas();
    private final Map<String, List<Enlace>> vecinos = new LinkedHashMap<>();
    private final Map<String, Point2D> puntos = new LinkedHashMap<>();
    private final Map<String, String> padres = new HashMap<>();
    private final Map<String, Color> colores = new HashMap<>();
    private List<CaminoPreferido> caminos = List.of();
    private String raiz;
    private int hojas, profundidad;
    private double zoom = 1, dx, dy, mouseX, mouseY;
    boolean claro;

    ArbolReal() {
        getChildren().add(canvas);
        setMinSize(150, 120);
        canvas.setOnScroll(e -> {
            zoom = Math.clamp(zoom*Math.exp(e.getDeltaY()*.002), .8, 6);
            dibujar();
            e.consume();
        });
        canvas.setOnMousePressed(e -> { mouseX = e.getX(); mouseY = e.getY(); });
        canvas.setOnMouseDragged(e -> {
            dx += e.getX()-mouseX; dy += e.getY()-mouseY;
            mouseX = e.getX(); mouseY = e.getY();
            dibujar();
        });
    }

    @Override protected void layoutChildren() {
        canvas.setWidth(getWidth());
        canvas.setHeight(getHeight());
        dibujar();
    }

    void ajustar() {
        zoom = 1; dx = 0; dy = 0;
        dibujar();
    }

    void poner(List<CaminoPreferido> nuevos) {
        caminos = nuevos;
        vecinos.clear(); puntos.clear(); padres.clear(); colores.clear();
        raiz = null; hojas = 0; profundidad = 0;
        if (caminos != null && !caminos.isEmpty()) {
            for (int i = 0; i < caminos.size(); i++) {
                CaminoPreferido camino = caminos.get(i);
                String primero = camino.nodos.getFirst();
                Color color = i < COLORES.length ? Color.web(COLORES[i])
                    : Color.hsb((i*137.508)%360, .57, .92);
                for (String nodo : camino.nodos) {
                    vecinos.computeIfAbsent(nodo, ignorado -> new ArrayList<>());
                    colores.put(nodo, color);
                }
                if (camino.pathParent == null) raiz = primero;
                else unir(camino.pathParent, primero, null);
                for (int j = 1; j < camino.nodos.size(); j++)
                    unir(camino.nodos.get(j-1), camino.nodos.get(j), color);
            }
            // Reorienta solo el dibujo. makeRoot puede cambiar la raíz interna durante un paso.
            if (vecinos.containsKey("FUENTE")) raiz = "FUENTE";
            ubicar(raiz, null, 0);
        }
        dibujar();
    }

    private void unir(String a, String b, Color color) {
        vecinos.computeIfAbsent(a, ignorado -> new ArrayList<>()).add(new Enlace(b, color));
        vecinos.computeIfAbsent(b, ignorado -> new ArrayList<>()).add(new Enlace(a, color));
    }

    private double ubicar(String nodo, String padre, int nivel) {
        padres.put(nodo, padre);
        profundidad = Math.max(profundidad, nivel);
        double suma = 0;
        int ramas = 0;
        for (Enlace enlace : vecinos.get(nodo)) {
            if (padres.containsKey(enlace.nodo())) continue;
            suma += ubicar(enlace.nodo(), nodo, nivel+1);
            ramas++;
        }
        double fila = ramas == 0 ? hojas++ : suma/ramas;
        puntos.put(nodo, new Point2D(nivel, fila));
        return fila;
    }

    void dibujar() {
        var g = canvas.getGraphicsContext2D();
        double w = canvas.getWidth(), h = canvas.getHeight();
        g.setFill(Color.web(claro ? "#EAF2FA" : "#0E1726"));
        g.fillRect(0, 0, w, h);
        g.setFill(Color.web(claro ? "#304765" : "#C4D4EB"));
        g.setFont(Font.font("Segoe UI", 12));
        g.setTextAlign(TextAlignment.LEFT);
        if (puntos.isEmpty()) {
            g.fillText(caminos == null ? "Árbol de más de 400 nodos." : "Ejecute una operación para ver sus caminos.", 12, 22);
            return;
        }
        g.fillText("Camino preferido  ━━━     Path-parent  ┄┄┄", 12, 20);
        double ancho = Math.max(1,w-64), alto = Math.max(1,h-70);
        var pantalla = new HashMap<String, Point2D>();
        puntos.forEach((nodo, p) -> pantalla.put(nodo, new Point2D(
            w/2 + dx + zoom*(profundidad == 0 ? 0 : ancho*(p.getX()/profundidad-.5)),
            h/2 + 12 + dy + zoom*(hojas < 2 ? 0 : alto*(p.getY()/(hojas-1)-.5)))));
        for (String nodo : puntos.keySet()) {
            Point2D a = pantalla.get(nodo);
            for (Enlace enlace : vecinos.get(nodo)) {
                if (!Objects.equals(padres.get(enlace.nodo()), nodo)) continue;
                Point2D b = pantalla.get(enlace.nodo());
                g.setStroke(enlace.color() == null ? Color.web("#8495AD") : enlace.color());
                g.setLineWidth(enlace.color() == null ? 1.4 : 4);
                if (enlace.color() == null) g.setLineDashes(4, 5);
                g.strokeLine(a.getX(), a.getY(), b.getX(), b.getY());
                g.setLineDashes();
            }
        }
        g.setTextAlign(TextAlignment.CENTER);
        double pasoX = ancho*zoom/Math.max(1, profundidad);
        double pasoY = alto*zoom/Math.max(1, hojas-1);
        for (String nodo : puntos.keySet()) {
            Point2D p = pantalla.get(nodo);
            boolean origen = nodo.equals(raiz);
            double r = origen ? 7 : Math.clamp(Math.min(pasoX, pasoY)*.24, 2, 6);
            g.setFill(colores.get(nodo));
            g.fillOval(p.getX()-r, p.getY()-r, 2*r, 2*r);
            if (origen || (pasoX >= 50 && pasoY >= 25)) {
                g.setFill(Color.web(claro ? "#304765" : "#E7F0FF"));
                g.fillText(nodo, p.getX(), p.getY()-r-4);
            }
        }
    }
}
