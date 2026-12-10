package redluz.app.ui;

import javafx.animation.AnimationTimer;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.geometry.Point2D;
import javafx.geometry.Rectangle2D;
import javafx.scene.text.Text;
import redluz.app.servicio.Medidas;
import redluz.app.servicio.Paleta;
import redluz.app.servicio.ServicioRed;
import java.util.*;
import java.util.function.Consumer;
import java.util.function.BiConsumer;

final class Mapa extends Region {
    final Canvas canvas=new Canvas();
    Paleta paleta = Paleta.porDefecto();
    double anotacion = 1;
    private record Trazado(String[] tramo, boolean activo, Point2D a, Point2D control, Point2D b) {
        Point2D punto(double u) {
            double v = 1 - u;
            return a.multiply(v*v).add(control.multiply(2*u*v)).add(b.multiply(u*u));
        }
    }
    private List<Trazado> trazados = List.of();
    private final List<Rectangle2D> etiquetas = new ArrayList<>();
    ServicioRed servicio;
    double escala=1,tx,ty;
    boolean auto=true,claro;
    final Map<String,Color> zonas=new HashMap<>();
    private List<String[]> activos=List.of(),abiertos=List.of();
    private List<ServicioRed.NodoVista> nodos=List.of();
    private double amplitud=1, desplazamiento;
    List<String> foco=List.of();
    Consumer<String> pulsarNodo=id->{};
    Consumer<String[]> pulsarTramo=t->{};
    BiConsumer<Double,Double> pulsarFondo=(a,b)->{};
    BiConsumer<String,String> conectar=(a,b)->{};
    String herramienta="seleccionar",desde;
    double mouseX,mouseY;
    private double inicioX,inicioY;
    private boolean arrastrado;
    final javafx.scene.control.Tooltip ayuda=new javafx.scene.control.Tooltip();
    boolean mostrarTooltip;
    Runnable prepararMovimiento = () -> {};
    private boolean inicioMovimiento;
    Mapa(){
        getChildren().add(canvas);setMinSize(180,160);
        canvas.setOnScroll(e->{zoom(Math.exp(e.getDeltaY()*.002),e.getX(),e.getY());e.consume();});
        canvas.setOnMousePressed(e->{
            inicioX=e.getX();inicioY=e.getY();arrastrado=false;inicioMovimiento=false;
            var n=nodoEn(inicioX,inicioY);
            desde=n==null?null:n.id();
        });
        canvas.setOnMouseDragged(e->{
            if(Math.hypot(e.getX()-inicioX,e.getY()-inicioY)>3)arrastrado=true;
            if(!arrastrado)return;
            mouseX=e.getX();mouseY=e.getY();
            if(desde!=null&&herramienta.equals("mover")){
                if (!inicioMovimiento) {prepararMovimiento.run(); inicioMovimiento=true;}
                servicio.mover(desde,mundoX(mouseX),mundoY(mouseY));nodos=servicio.nodos();
            }else if(desde==null||!herramienta.equals("conectar")){
                tx+=e.getX()-inicioX;ty+=e.getY()-inicioY;auto=false;
            }
            inicioX=e.getX();inicioY=e.getY();actualizarTrazados();dibuja();
        });
        canvas.setOnMouseReleased(e->{
            var n=nodoEn(e.getX(),e.getY());
            if(arrastrado){
                if(desde!=null&&n!=null&&herramienta.equals("conectar"))conectar.accept(desde,n.id());
            }else if(n!=null)pulsarNodo.accept(n.id());
            else if(tramoEn(e.getX(),e.getY())!=null)pulsarTramo.accept(tramoEn(e.getX(),e.getY()));
            else pulsarFondo.accept(mundoX(e.getX()),mundoY(e.getY()));
            desde=null;dibuja();
        });
        javafx.scene.control.Tooltip.install(canvas,ayuda);
        canvas.setOnMouseMoved(e->{
            if(!mostrarTooltip)return;
            var n=nodoEn(e.getX(),e.getY());
            if(n!=null){ayuda.setText(n.id()+" · "+n.tipo()+" · "+(zonas.containsKey(n.id())?"con luz":"sin luz"));return;}
            var t=tramoEn(e.getX(),e.getY());
            ayuda.setText(t==null?"Desplace el mapa o gire la rueda":t[0]+" — "+t[1]+" · "+t[2]+" km");
        });
        new AnimationTimer(){
            long anterior;
            @Override public void handle(long ahora){
                if(ahora-anterior<40_000_000 || getScene()==null || !isVisible())return;
                anterior=ahora;desplazamiento=ahora/45_000_000.0;dibuja();
            }
        }.start();
    }
    void red(ServicioRed s){servicio=s;auto=true;foco=List.of();refrescar();requestLayout();}
    void refrescar(){
        if(servicio==null)return;
        nodos=servicio.nodos(); activos=servicio.tramos(); abiertos=servicio.abiertos();
        zonas.clear();
        var asignacion = new LinkedHashMap<String, Color>();
        for (var n : nodos) if (n.tipo().equals("SUBESTACION"))
            asignacion.put(n.id(), Color.web(paleta.color("zona" + asignacion.size()%8)));
        for (var n : nodos) {
            if (!servicio.red().tieneLuz(n.id())) continue;
            String zona = servicio.zona(n.id());
            zonas.put(n.id(), asignacion.getOrDefault(zona, Color.web(paleta.color("zona0"))));
        }
        actualizarTrazados();
        dibuja();
    }
    @Override protected void layoutChildren(){
        canvas.setWidth(getWidth());canvas.setHeight(getHeight());if(auto)encuadre();actualizarTrazados();dibuja();
    }
    void escalaAnotacion(double escala) {
        anotacion = escala;
        actualizarTrazados();
        dibuja();
    }

    void ajustar(){auto=true;encuadre();actualizarTrazados();dibuja();}

    void enfocar(double x, double y, double factor) {
        ajustar();
        escala *= factor;
        tx = getWidth()/2 - x*escala;
        ty = getHeight()/2 - y*escala;
        auto = false;
        actualizarTrazados();
        dibuja();
    }
    private void encuadre(){
        if(nodos.isEmpty())return;
        double x0=nodos.stream().mapToDouble(ServicioRed.NodoVista::x).min().orElse(0), x1=nodos.stream().mapToDouble(ServicioRed.NodoVista::x).max().orElse(0);
        double y0=nodos.stream().mapToDouble(ServicioRed.NodoVista::y).min().orElse(0), y1=nodos.stream().mapToDouble(ServicioRed.NodoVista::y).max().orElse(0);
        amplitud=Math.max(.01,Math.max(x1-x0,y1-y0));
        double margenX = Math.min(110, getWidth()*.23);
        double margenY = Math.min(85, getHeight()*.30);
        escala=Math.min(Math.max(1,getWidth()-margenX)/Math.max(.01,x1-x0),Math.max(1,getHeight()-margenY)/Math.max(.01,y1-y0));
        tx=getWidth()/2-escala*(x0+x1)/2;ty=getHeight()/2-escala*(y0+y1)/2;
    }
    double x(double v){return escala*v+tx;}
    double y(double v){return escala*v+ty;}
    double mundoX(double p){return (p-tx)/escala;}
    double mundoY(double p){return (p-ty)/escala;}
    void zoom(double factor,double px,double py){
        double sig=Math.min(100000,Math.max(.01,escala*factor));
        tx=px-(px-tx)*sig/escala;ty=py-(py-ty)*sig/escala;escala=sig;auto=false;actualizarTrazados();dibuja();
    }
    private ServicioRed.NodoVista nodoEn(double x,double y){
        ServicioRed.NodoVista elegido=null;double distancia=Double.POSITIVE_INFINITY;
        for(var n:nodos){double d=Math.hypot(x(n.x())-x,y(n.y())-y);if(d<=radio(n.tipo()) && d<distancia){distancia=d;elegido=n;}}
        return elegido;
    }
    private String[] tramoEn(double px,double py){
        String[] elegido=null;double minimo=7;
        Point2D cursor = new Point2D(px, py);
        for (Trazado t : trazados) {
            if (!t.activo()) continue;
            Point2D anterior = t.a();
            for (int i=1; i<=24; i++) {
                Point2D siguiente = t.punto(i/24.0);
                double d = distancia(cursor, anterior, siguiente);
                if (d < minimo) { minimo = d; elegido = t.tramo(); }
                anterior = siguiente;
            }
        }
        return elegido;
    }
    private double radio(String tipo) {
        int diametro = switch (tipo) {
            case "SUBESTACION" -> Medidas.ICONO_SUBESTACION;
            case "POSTE" -> Medidas.ICONO_POSTE;
            default -> Medidas.ICONO_CASA;
        };
        return diametro*anotacion/2;
    }

    private void actualizarTrazados() {
        var centros = new LinkedHashMap<String, Point2D>();
        var radios = new HashMap<String, Double>();
        for (var nodo : nodos) {
            centros.put(nodo.id(), new Point2D(x(nodo.x()), y(nodo.y())));
            radios.put(nodo.id(), radio(nodo.tipo()));
        }
        var nuevos = new ArrayList<Trazado>();
        for (String[] t : activos) agregarTrazado(nuevos, t, true, centros, radios);
        for (String[] t : abiertos) agregarTrazado(nuevos, t, false, centros, radios);
        trazados = nuevos;
    }

    private void agregarTrazado(List<Trazado> nuevos, String[] tramo, boolean activo,
                                Map<String, Point2D> centros, Map<String, Double> radios) {
        Point2D a = centros.get(tramo[0]), b = centros.get(tramo[1]);
        if (a == null || b == null || a.equals(b)) return;
        Point2D medio = a.midpoint(b);
        Point2D delta = b.subtract(a).normalize();
        Point2D normal = new Point2D(-delta.getY(), delta.getX());
        var obstaculos = new LinkedHashMap<Point2D, Double>();
        for (var nodo : centros.entrySet()) {
            if (nodo.getKey().equals(tramo[0]) || nodo.getKey().equals(tramo[1])) continue;
            double margen = Math.max(14, radios.get(nodo.getKey()) + 3);
            Point2D punto = nodo.getValue();
            double proyeccion = punto.subtract(a).dotProduct(delta);
            if (proyeccion > 0 && proyeccion < a.distance(b)
                && distancia(punto, a, b) < 60 + margen)
                obstaculos.merge(punto, margen, Math::max);
        }
        Trazado mejor = new Trazado(tramo, activo, a, medio, b);
        double holgura = holgura(mejor, obstaculos);
        // Prueba curvas a ambos lados y conserva la de menor desvío que deja paso.
        double maximo = Math.clamp(a.distance(b)*1.4, 36, 120);
        for (int desvio = 12; holgura < -0.01 && desvio <= maximo; desvio += 12) {
            for (int lado : new int[]{-1, 1}) {
                var candidato = new Trazado(tramo, activo, a, medio.add(normal.multiply(lado*desvio)), b);
                double libre = holgura(candidato, obstaculos);
                if (libre > holgura) { mejor = candidato; holgura = libre; }
                if (holgura >= 0) break;
            }
        }
        nuevos.add(mejor);
    }

    private static double holgura(Trazado tramo, Map<Point2D, Double> obstaculos) {
        double minimo = Double.POSITIVE_INFINITY;
        Point2D anterior = tramo.a();
        for (int i = 1; i <= 24; i++) {
            Point2D siguiente = tramo.punto(i/24.0);
            for (var nodo : obstaculos.entrySet()) {
                Point2D centro = nodo.getKey();
                // Al superponerse dos iconos al alejar, el extremo limita la holgura posible.
                double margen = Math.min(nodo.getValue(), Math.min(centro.distance(tramo.a()), centro.distance(tramo.b()))*.90);
                minimo = Math.min(minimo, distancia(centro, anterior, siguiente) - margen);
            }
            anterior = siguiente;
        }
        return minimo;
    }

    private static double distancia(Point2D punto, Point2D a, Point2D b) {
        Point2D delta = b.subtract(a);
        double norma = delta.dotProduct(delta);
        if (norma == 0) return punto.distance(a);
        double u = Math.clamp(punto.subtract(a).dotProduct(delta)/norma, 0, 1);
        return punto.distance(a.add(delta.multiply(u)));
    }

    void dibuja(){
        var g=canvas.getGraphicsContext2D();
        double w=canvas.getWidth(),h=canvas.getHeight();
        g.setFill(Color.web(claro?"#edf4fa":"#0e1726"));g.fillRect(0,0,w,h);
        g.setStroke(Color.web(claro?"#d9e5ef":"#19263b"));g.setLineWidth(1);
        for(int a=0;a<w;a+=32)g.strokeLine(a,0,a,h);
        for(int a=0;a<h;a+=32)g.strokeLine(0,a,w,a);
        if(servicio==null)return;
        boolean detalle=nodos.size()<100||escala*amplitud>1500;
        etiquetas.clear();
        for (Trazado t : trazados) tramo(g, t);
        if(desde!=null&&arrastrado&&herramienta.equals("conectar")){
            double[] a=servicio.posicion(desde);
            if(a!=null){g.setStroke(Color.web("#f2bc63"));g.setLineDashes(5,5);g.strokeLine(x(a[0]),y(a[1]),mouseX,mouseY);g.setLineDashes();}
        }
        boolean sectores = nodos.stream().filter(n -> n.tipo().equals("SUBESTACION")).limit(2).count() > 1;
        for(var n:nodos){
            double x=x(n.x()),y=y(n.y());
            if(x<-20||y<-20||x>w+20||y>h+20)continue;
            Color zona=zonas.get(n.id());
            double r=radio(n.tipo());
            if(foco.contains(n.id())){
                g.setStroke(Color.web("#f195ff"));g.setLineWidth(3);g.strokeOval(x-r-4,y-r-4,2*r+8,2*r+8);
            }
            if (sectores) {
                Color halo = zona == null ? Color.web(paleta.color("sinLuz")) : zona.deriveColor(0, 1, 1, .26);
                g.setFill(halo);
                g.fillOval(x-r-3, y-r-3, 2*r+6, 2*r+6);
            }
            String clave = switch (n.tipo()) {
                case "SUBESTACION" -> "subestacion";
                case "POSTE" -> "poste";
                default -> "casa";
            };
            dibujarIcono(g,n.tipo(),x,y,r,Color.web(paleta.color(zona == null ? "sinLuz" : clave)));
            if(zona==null&&n.tipo().equals("CLIENTE")){
                g.setStroke(Color.web(paleta.color("xSinLuz")));g.setLineWidth(3);
                double lado = r*.46;
                g.strokeLine(x-lado,y-lado/2,x+lado,y+lado*1.4);
                g.strokeLine(x-lado,y+lado*1.4,x+lado,y-lado/2);
            }
        }
        for (var n : nodos) {
            double px = x(n.x()), py = y(n.y()), r = radio(n.tipo());
            if (detalle || n.tipo().equals("SUBESTACION"))
                etiqueta(g, n.id(), px+r+5, py-4, Medidas.TEXTO_ID);
        }
        if (detalle) for (Trazado t : trazados) {
            if (t.a().distance(t.b()) < 28) continue;
            Point2D medio = t.punto(.5);
            etiqueta(g, String.format(Locale.US, "%.2f km", Double.parseDouble(t.tramo()[2])),
                medio.getX()+4, medio.getY()-5, Medidas.TEXTO_KM);
        }
        g.setFill(Color.web(claro?"#405670":"#9aacc3"));g.setFont(Font.font("Segoe UI",12));
        g.fillText("Transformador  /  poste  /  casa     ·     Tramo punteado: abierto",18,h-16);
    }
    private void etiqueta(GraphicsContext g, String valor, double x, double y, int medida) {
        if (x < 0 || y < 0 || x > canvas.getWidth() || y > canvas.getHeight()-25) return;
        Font fuente = Font.font("Segoe UI", medida*anotacion);
        Text texto = new Text(valor);
        texto.setFont(fuente);
        double ancho = texto.getLayoutBounds().getWidth();
        double alto = fuente.getSize()+5;
        Rectangle2D caja = new Rectangle2D(x-3, y-alto+4, ancho+6, alto);
        if (caja.getMaxX() > canvas.getWidth() || etiquetas.stream().anyMatch(caja::intersects)) return;
        etiquetas.add(caja);
        g.setFill(Color.web("#101827DD"));
        g.fillRoundRect(caja.getMinX(), caja.getMinY(), caja.getWidth(), alto, 5, 5);
        g.setFill(Color.web("#EEF5FF"));
        g.setFont(fuente);
        g.fillText(valor, x, y);
    }

    private void tramo(GraphicsContext g, Trazado t) {
        Color zona = zonas.get(t.tramo()[0]);
        g.setStroke(!t.activo() ? Color.web(paleta.color("cortado"))
            : zona == null ? Color.web(paleta.color("sinLuz")) : zona);
        g.setLineWidth(Medidas.LINEA*anotacion);
        if (!t.activo()) g.setLineDashes(7, 5);
        g.beginPath();
        g.moveTo(t.a().getX(), t.a().getY());
        g.quadraticCurveTo(t.control().getX(), t.control().getY(), t.b().getX(), t.b().getY());
        g.stroke();
        g.setLineDashes();
        double d = t.a().distance(t.b());
        if (t.activo() && zona != null && d > 12) {
            Point2D punto = t.punto((desplazamiento%d)/d);
            g.setFill(Color.web("#F3FDFF"));
            g.fillOval(punto.getX()-1.8, punto.getY()-1.8, 3.6, 3.6);
        }
    }
    static void dibujarIcono(GraphicsContext g,String tipo,double x,double y,double r,Color color){
        g.setLineWidth(Math.max(2, r*.21));g.setFill(color);g.setStroke(color);
        switch(tipo){
            case "SUBESTACION" -> {
                g.setFill(color.deriveColor(0, 1, 1, .22));
                g.fillRoundRect(x-r-5,y-r-5,2*r+10,2*r+10,12,12);
                g.setFill(color);
                g.fillRoundRect(x-r,y-r,2*r,2*r,6,6);
                g.setFill(Color.WHITE);
                g.fillPolygon(new double[]{x+.12*r,x-.48*r,x-.02*r,x-.22*r,x+.48*r,x+.06*r},
                    new double[]{y-.77*r,y+.10*r,y+.10*r,y+.77*r,y-.23*r,y-.23*r},6);
            }
            case "POSTE" -> {
                g.setLineWidth(Math.max(3, r*.28));
                g.strokeLine(x,y-r,x,y+r);g.strokeLine(x-r,y-r*.42,x+r,y-r*.42);
                g.strokeLine(x-r*.74,y-r*.74,x-r*.74,y-r*.42);
                g.strokeLine(x+r*.74,y-r*.74,x+r*.74,y-r*.42);
                g.strokeLine(x-r*.4,y+r,x+r*.4,y+r);
            }
            default -> g.strokePolygon(new double[]{x-r,x,x+r,x+r*.72,x+r*.72,x-r*.72,x-r*.72},
                new double[]{y,y-r,y,y,y+r,y+r,y},7);
        }
    }
}
