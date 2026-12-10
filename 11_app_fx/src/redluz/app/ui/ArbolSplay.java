package redluz.app.ui;

import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.TextAlignment;
import redluz.app.traza.Foto;
import redluz.app.servicio.Medidas;
import java.util.ArrayList;
import java.util.List;

final class ArbolSplay extends Region {
    private final Canvas canvas=new Canvas();
    private final List<Punto> nodos=new ArrayList<>();
    private Foto foto;
    private double escala=1,tx,ty,anteriorX,anteriorY;
    boolean seguir=true,claro;
    private record Punto(Foto foto,double x,double y,Punto padre){}
    ArbolSplay(){
        getChildren().add(canvas);setMinHeight(140);
        canvas.setOnScroll(e->{
            double finalEscala=Math.clamp(escala*Math.exp(e.getDeltaY()*.002),.18,5);
            tx=e.getX()-(e.getX()-tx)*finalEscala/escala;
            ty=e.getY()-(e.getY()-ty)*finalEscala/escala;escala=finalEscala;dibujar();e.consume();
        });
        canvas.setOnMousePressed(e->{anteriorX=e.getX();anteriorY=e.getY();});
        canvas.setOnMouseDragged(e->{tx+=e.getX()-anteriorX;ty+=e.getY()-anteriorY;anteriorX=e.getX();anteriorY=e.getY();dibujar();});
    }
    @Override protected void layoutChildren(){
        canvas.setWidth(getWidth());canvas.setHeight(getHeight());encuadrar();dibujar();
    }
    void poner(Foto f){
        boolean vacio=foto==null;foto=f;nodos.clear();armar(f, 0, null, new int[]{0});
        if(seguir||vacio)encuadrar();
        dibujar();
    }
    // Una columna por posición en el recorrido en orden y una fila por profundidad.
    private void armar(Foto n, int nivel, Punto padre, int[] columna) {
        if (n == null) return;
        int inicio = columna[0];
        int posicion = inicio + contar(n.izq);
        var punto = new Punto(n, posicion*62, nivel*66, padre);
        nodos.add(punto);
        armar(n.izq, nivel+1, punto, columna);
        columna[0] = posicion+1;
        armar(n.der, nivel+1, punto, columna);
    }

    private static int contar(Foto n) {
        return n == null ? 0 : 1 + contar(n.izq) + contar(n.der);
    }
    void ajustar(){encuadrar();dibujar();}
    private void encuadrar(){
        if(nodos.isEmpty())return;
        var zona=nodos;
        double a=zona.stream().mapToDouble(Punto::x).min().orElse(0),b=zona.stream().mapToDouble(Punto::x).max().orElse(0);
        double c=zona.stream().mapToDouble(Punto::y).min().orElse(0),d=zona.stream().mapToDouble(Punto::y).max().orElse(0);
        escala=Math.min(1.35,Math.min(Math.max(1,getWidth()-100)/(b-a+55),Math.max(1,getHeight()-85)/(d-c+55)));
        tx=getWidth()/2-(a+b)*escala/2;ty=getHeight()/2-(c+d)*escala/2;
    }
    private double px(Punto p){return tx+p.x*escala;}
    private double py(Punto p){return ty+p.y*escala;}
    void dibujar(){
        var g=canvas.getGraphicsContext2D();
        double w=getWidth(),h=getHeight();
        g.setFill(Color.web(claro?"#eaf2fa":"#0e1726"));g.fillRect(0,0,w,h);
        g.setTextAlign(TextAlignment.LEFT);g.setFont(Font.font("Segoe UI",12));
        g.setFill(Color.web(claro?"#304765":"#a8bdde"));
        if(nodos.isEmpty()){g.fillText("El árbol aparece al ejecutar una operación.",14,23);return;}
        if(foto.pathParent!=null){
            var raiz=nodos.getFirst();
            g.setStroke(Color.web("#b490fa"));g.setLineDashes(5,4);
            g.strokeLine(px(raiz),py(raiz)-40,px(raiz),py(raiz));g.setLineDashes();
            g.fillText("Path-parent: "+foto.pathParent,14,21);
        }
        g.setStroke(Color.web("#6b83a4"));g.setLineWidth(1.3);
        for(var p:nodos)if(p.padre!=null)g.strokeLine(px(p.padre),py(p.padre),px(p),py(p));
        g.setTextAlign(TextAlignment.CENTER);
        for(var p:nodos)dibujarNodo(g,p);
    }
    private void dibujarNodo(GraphicsContext g,Punto p){
        var n=p.foto;double x=px(p),y=py(p),r=Medidas.ARBOL_RADIO*Math.max(1, escala/1.35);
        g.setFill(Color.web(n.destacado>0?"#c584f4":"#263c5d"));
        g.setStroke(Color.web(n.destacado>0?"#f1caff":"#82a5d6"));
        if(n.tipo.equals("tramo")){
            double[] xs={x,x+r,x,x-r},ys={y-r,y,y+r,y};g.fillPolygon(xs,ys,4);g.strokePolygon(xs,ys,4);
        }else if(n.tipo.equals("virtual")){
            g.fillRect(x-r,y-r,2*r,2*r);g.strokeRect(x-r,y-r,2*r,2*r);
        }else{g.fillOval(x-r,y-r,2*r,2*r);g.strokeOval(x-r,y-r,2*r,2*r);}
        g.setFill(Color.web(n.destacado>0?"#271735":"#eef5ff"));g.setFont(Font.font(Medidas.ARBOL_TEXTO));
        g.fillText(n.tipo.equals("tramo")?String.format(java.util.Locale.US,"%.2f",n.km):n.etiqueta,x,y+5,r*2.7);
        if(n.invertido){g.setFill(Color.web("#fbb86c"));g.fillText("↺",x+r+7,y-r);}
        if(escala>1.15){
            g.setFill(Color.web(claro?"#344b69":"#a8bdde"));
            g.fillText(String.format(java.util.Locale.US,"%.2f km · %d tramos · marca %d",n.sumaKm,n.sumaTramos,n.maxMarca),x,y+r+13,140);
        }
    }
}
