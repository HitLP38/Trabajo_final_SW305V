package redluz.app.ui;

import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.util.Duration;
import redluz.app.servicio.ServicioRed;
import redluz.app.traza.Paso;
import java.util.List;
import java.util.function.Consumer;

final class Reproductor {
    final ArbolSplay arbol=new ArbolSplay();
    final ArbolReal arbolReal = new ArbolReal();
    final VBox vistaArbol, vistaReal, vistaPasos;
    final HBox controles;
    final Label mensaje=new Label("Ejecute una operación para ver sus pasos.");
    final Label contador=new Label("paso 0 / 0");
    final ListView<String> historial=new ListView<>();
    final ComboBox<String> velocidad=new ComboBox<>();
    private final Button play=new Button("▶");
    private final TextArea codigo;
    final ComboBox<String> archivo;
    private final Consumer<List<String>> foco;
    private List<Paso> pasos=List.of();
    private int actual=-1;
    private Timeline reloj;
    private boolean seleccionInterna;
    private int letra=13;

    Reproductor(TextArea codigo,ComboBox<String> archivo,Consumer<List<String>> foco){
        this.codigo=codigo;this.archivo=archivo;this.foco=foco;
        velocidad.getItems().setAll("Lenta","Normal","Rápida");velocidad.setValue("Normal");
        play.setOnAction(e->{if(reloj==null)reproducir();else pausa();});
        controles=new HBox(5,boton("⏮",()->saltar(0)),boton("◀",()->saltar(actual-1)),play,
                boton("▶|",()->saltar(actual+1)),boton("⏭",()->saltar(pasos.size()-1)),contador,velocidad,
                boton("A−",()->letra(-1)),boton("A+",()->letra(1)));
        mensaje.getStyleClass().add("paso-mensaje");mensaje.setWrapText(true);
        CheckBox seguir=new CheckBox("Seguir el paso");seguir.setSelected(true);
        seguir.selectedProperty().addListener((o,a,b)->{arbol.seguir=b;if(actual>=0)arbol.poner(pasos.get(actual).foto);});
        var barraArbol=new HBox(10,seguir,boton("Ajustar árbol",arbol::ajustar));
        vistaArbol=new VBox(6,RedLuzFx.titulo("Árbol splay"),barraArbol,mensaje,arbol);VBox.setVgrow(arbol,Priority.ALWAYS);
        vistaArbol.getStyleClass().add("panel");
        vistaReal = new VBox(6, boton("Ajustar árbol real", arbolReal::ajustar), arbolReal);
        vistaReal.getStyleClass().add("panel");
        VBox.setVgrow(arbolReal, Priority.ALWAYS);
        Button minimizar=boton("Minimizar",()->{boolean v=!historial.isVisible();historial.setVisible(v);historial.setManaged(v);});
        vistaPasos=new VBox(6,new HBox(10,RedLuzFx.titulo("Pasos"),minimizar),historial);
        vistaPasos.getStyleClass().add("panel");VBox.setVgrow(historial,Priority.ALWAYS);
        historial.getSelectionModel().selectedIndexProperty().addListener((o,a,b)->{if(!seleccionInterna&&b.intValue()>=0)saltar(b.intValue());});
        velocidad.valueProperty().addListener((o,a,b)->{if(reloj!=null){pausa();reproducir();}});
    }
    static Button boton(String texto,Runnable accion){Button b=new Button(texto);b.setOnAction(e->accion.run());return b;}
    void pasos(List<Paso> nuevos,boolean animar){
        pausa();pasos=nuevos;actual=-1;
        seleccionInterna=true;
        historial.getItems().setAll(pasos.stream().map(p->p.metodo+" · "+p.mensaje).toList());
        seleccionInterna=false;
        if(pasos.isEmpty()){
            contador.setText("paso 0 / 0");mensaje.setText("Ejecute una operación para ver sus pasos.");arbol.poner(null);arbolReal.poner(List.of());foco.accept(List.of());return;
        }
        mostrar(0);
        if(animar)reproducir();
    }
    void saltoMedio(){
        if(pasos.isEmpty())return;
        int mitad = pasos.size()/2;
        int elegido = mitad;
        int distancia = pasos.size();
        for (int i = 0; i < pasos.size(); i++) {
            Paso paso = pasos.get(i);
            if (tamano(paso.foto) < 5 || paso.caminos == null
                || paso.caminos.stream().noneMatch(c -> c.nodos.contains("FUENTE"))) continue;
            if (Math.abs(i-mitad) < distancia) {
                elegido = i;
                distancia = Math.abs(i-mitad);
            }
        }
        saltar(elegido);
    }
    private static int tamano(redluz.app.traza.Foto foto) {
        return foto == null ? 0 : 1 + tamano(foto.izq) + tamano(foto.der);
    }

    void saltar(int i){pausa();mostrar(i);}
    private void mostrar(int i){
        if(pasos.isEmpty())return;
        actual=Math.clamp(i,0,pasos.size()-1);
        Paso p=pasos.get(actual);
        contador.setText("paso "+(actual+1)+" / "+pasos.size());mensaje.setText(p.mensaje);
        if(!p.archivo.equals(archivo.getValue()))archivo.setValue(p.archivo);
        String s=codigo.getText();
        int pos=s.indexOf(p.trozo);
        if(pos>=0){int inicio=s.lastIndexOf('\n',pos)+1,fin=s.indexOf('\n',pos);
            codigo.selectRange(inicio,fin<0?s.length():fin);codigo.setScrollTop(Math.max(0,s.substring(0,inicio).lines().count()*18-80));}
        seleccionInterna=true;historial.getSelectionModel().select(actual);historial.scrollTo(actual);seleccionInterna=false;
        arbol.poner(p.foto);arbolReal.poner(p.caminos);foco.accept(p.foco);
    }
    private void reproducir(){
        if(pasos.isEmpty())return;
        if(actual==pasos.size()-1)mostrar(0);
        int ms=switch(velocidad.getValue()){case "Lenta"->860;case "Rápida"->130;default->380;};
        reloj=new Timeline(new KeyFrame(Duration.millis(ms),e->{if(actual+1>=pasos.size())pausa();else mostrar(actual+1);}));
        reloj.setCycleCount(Timeline.INDEFINITE);play.setText("⏸");reloj.play();
    }
    void pausa(){if(reloj!=null){reloj.stop();reloj=null;}play.setText("▶");}
    private void letra(int delta){letra=Math.clamp(letra+delta,9,24);codigo.setStyle("-fx-font-size:"+letra+"px");}
}
