package redluz.app.ui;

import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.stage.Stage;
import javafx.stage.FileChooser;
import redluz.app.servicio.*;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.*;
import javax.imageio.ImageIO;

public final class RedLuzFx extends Application {
    final StackPane superficie=new StackPane();
    final BorderPane raiz=new BorderPane();
    final Mapa mapa=new Mapa();
    final ComboBox<String> selector=new ComboBox<>();
    final Label escenario=new Label(),estado=new Label();
    final ListView<String> eventos=new ListView<>();
    final TextArea codigo=new TextArea();
    Reproductor reproductor;
    VBox mapaPanel, eventosPanel, vistaCodigo, vistaBitacora;
    final Map<String,VBox> panelesVista = new LinkedHashMap<>();
    final Map<String,CheckMenuItem> opcionesVista = new LinkedHashMap<>();
    final SplitPane centro = new SplitPane(), izquierda = new SplitPane(), derecha = new SplitPane();
    static final String ARBOL_REAL = "Árbol real (caminos preferidos)";
    final SplitPane arbolesExpo = new SplitPane();
    String maximizado;
    boolean expo;
    final Pane ventanas = new Pane();
    final ListView<String> bitacora = new ListView<>();
    TextField campoMapa;
    String tipoInsercion;
    record Edicion(String json, int evento) {}
    final Deque<Edicion> deshacer = new ArrayDeque<>(), rehacer = new ArrayDeque<>();
    final Button botonDeshacer = new Button("Deshacer"), botonRehacer = new Button("Rehacer");
    final TextField kmEditor = new TextField("0.10");
    final Label avisoEditor = new Label();
    final ToggleGroup herramientas = new ToggleGroup();
    ServicioRed servicio;
    Stage ventana;
    Scene escena;
    int siguiente;
    String ultima="Sin operaciones";

    @Override public void start(Stage stage){
        ventana=stage;
        superficie.getChildren().addAll(raiz, ventanas); ventanas.setPickOnBounds(false);
        escena=new Scene(superficie,1600,900,Color.web("#101a29"));
        escena.getStylesheets().add(getClass().getResource("/redluz/app/recursos/estilos/oscuro.css").toExternalForm());
        stage.setTitle("RedLuz FX · Red eléctrica dinámica");stage.setScene(escena);
        stage.setMinWidth(950);stage.setMinHeight(650);
        try {
            mapa.paleta = Paleta.cargar(archivoColores());
        } catch (java.io.IOException | IllegalArgumentException e) {
            System.err.println("No se pudieron cargar los colores: " + e.getMessage());
        }
        preparar();
        if (!getParameters().getRaw().contains("--capturas")) {
            var espacio = javafx.stage.Screen.getPrimary().getVisualBounds();
            stage.setWidth(Math.min(1616, espacio.getWidth()));
            stage.setHeight(Math.min(939, espacio.getHeight()));
        }
        stage.show(); stage.centerOnScreen();
        cargar("magdalena");
        var args=getParameters().getRaw();
        if(args.size()==2 && args.get(0).equals("--capturas"))Platform.runLater(()->{
            try{capturas(Path.of(args.get(1)));}catch(Exception e){e.printStackTrace();}
            finally{stage.close();Platform.exit();}
        });
    }
    void preparar(){
        Label marca=new Label("RedLuz FX");marca.getStyleClass().add("marca");
        selector.getItems().setAll(ServicioRed.escenarios());selector.setValue("magdalena");
        selector.setOnAction(e->{if(selector.getValue()!=null)cargar(selector.getValue());});
        Button ajustar=new Button("Ajustar mapa");ajustar.setOnAction(e->mapa.ajustar());
        HBox barra=new HBox(14,marca,new Label("Escenario"),selector,ajustar);
        barra.getStyleClass().add("barra");
        MenuButton operaciones = new MenuButton("Operación");
        for (String op : List.of("CONECTAR", "CORTAR", "LUZ", "RUTA", "ZONA", "AFECTADOS", "NODO")) {
            MenuItem item = new MenuItem(nombreOperacion(op));
            item.setOnAction(e -> abrirOperacion(op));
            operaciones.getItems().add(item);
        }
        MenuButton ayuda = new MenuButton("Ayuda");
        MenuItem controles = new MenuItem("Controles");
        controles.setOnAction(e -> tarjeta("Controles").getChildren().add(
            new Label("Rueda: acercar · Arrastra el fondo: desplazar\n0: ajustar mapa · Esc: restaurar paneles")));
        ayuda.getItems().add(controles);
        barra.getChildren().addAll(1, List.of(menuArchivo(), operaciones, menuVista(), ayuda));
        raiz.setTop(barra);
        mapa.pulsarNodo = id -> {
            if (mapa.herramienta.equals("eliminar")) {
                eliminarNodo(id);
                return;
            }
            if (campoMapa != null && campoMapa.getScene() != null) campoMapa.setText(id);
        };
        Button paso=new Button("▶ Siguiente evento");paso.getStyleClass().add("principal");paso.setOnAction(e->siguienteEvento());
        Button reiniciar=new Button("Desde el inicio");reiniciar.setOnAction(e->{if(selector.getValue()!=null)cargar(selector.getValue());});
        eventosPanel=new VBox(10,titulo("Eventos del escenario"),paso,reiniciar,eventos);
        bitacora.setPrefHeight(88);
        vistaBitacora = new VBox(6,titulo("Bitácora"), bitacora);
        vistaBitacora.getStyleClass().add("panel"); VBox.setVgrow(bitacora, Priority.ALWAYS);
        eventosPanel.getStyleClass().add("panel");VBox.setVgrow(eventos,Priority.ALWAYS);
        ComboBox<String> archivo=new ComboBox<>();
        archivo.getItems().setAll("RedElectrica","LinkCutTree","Nodo");archivo.setValue("RedElectrica");
        archivo.setOnAction(e->codigo.setText(ServicioRed.recurso("java/"+archivo.getValue()+".java.txt")));
        codigo.setEditable(false);codigo.setText(ServicioRed.recurso("java/RedElectrica.java.txt"));
        reproductor=new Reproductor(codigo,archivo,f->{mapa.foco=f;mapa.dibuja();});
        vistaCodigo=new VBox(8,titulo("Código Java"),archivo,reproductor.controles,codigo);
        vistaCodigo.getStyleClass().add("panel");VBox.setVgrow(codigo,Priority.ALWAYS);
        mapaPanel=new VBox(7,escenario,editor(),mapa);mapaPanel.getStyleClass().add("panel");VBox.setVgrow(mapa,Priority.ALWAYS);
        izquierda.setOrientation(javafx.geometry.Orientation.VERTICAL);
        derecha.setOrientation(javafx.geometry.Orientation.VERTICAL);
        registrarPanel("Mapa", mapaPanel);
        registrarPanel("Árbol splay", reproductor.vistaArbol);
        registrarPanel(ARBOL_REAL, reproductor.vistaReal);
        registrarPanel("Código", vistaCodigo);
        registrarPanel("Pasos", reproductor.vistaPasos);
        registrarPanel("Eventos", eventosPanel);
        registrarPanel("Bitácora", vistaBitacora);
        mapa.mostrarTooltip = true;
        distribuir();
        estado.getStyleClass().add("estado");raiz.setBottom(estado);
        escena.setOnKeyPressed(e->{if(e.getTarget() instanceof TextInputControl || e.getTarget() instanceof ComboBox<?>)return;
            if(e.getCode()==KeyCode.E)siguienteEvento();
            if(e.getCode()==KeyCode.DIGIT0)mapa.ajustar();
            if(e.getCode()==KeyCode.ESCAPE){maximizado=null;distribuir();}});
    }
    MenuButton menuVista() {
        MenuButton menu = new MenuButton("Vista");
        for (String nombre : List.of("Mapa","Árbol splay",ARBOL_REAL,"Código","Pasos","Eventos","Bitácora")) {
            CheckMenuItem opcion = new CheckMenuItem(nombre); opcion.setSelected(true);
            opcion.setOnAction(e -> {maximizado = null; distribuir();});
            opcionesVista.put(nombre, opcion);
            menu.getItems().add(opcion);
        }
        MenuItem completa = new MenuItem("Distribución completa");
        completa.setOnAction(e -> modoExpo(false));
        MenuItem presentacion = new MenuItem("Distribución de la expo");
        presentacion.setOnAction(e -> modoExpo(true));
        CheckMenuItem claro = new CheckMenuItem("Tema claro");
        claro.setOnAction(e -> tema(claro.isSelected()));
        Slider escala = new Slider(60, 200, 100);
        escala.setBlockIncrement(5);
        Label porcentaje = new Label("100 %");
        escala.setAccessibleText("Escala de anotación");
        escala.valueProperty().addListener((o, anterior, valor) -> {
            porcentaje.setText(Math.round(valor.doubleValue()) + " %");
            mapa.escalaAnotacion(valor.doubleValue()/100);
        });
        Menu anotacion = new Menu("Escala de anotación");
        anotacion.getItems().add(new CustomMenuItem(new VBox(5, porcentaje, escala), false));
        MenuItem colores = new MenuItem("Colores…");
        colores.setOnAction(e -> abrirColores());
        menu.getItems().addAll(new SeparatorMenuItem(), completa, presentacion, claro, anotacion, colores);
        return menu;
    }
    private Path archivoColores() {
        String datos = System.getenv("APPDATA");
        return Path.of(datos == null || datos.isBlank() ? System.getProperty("user.home") : datos,
            "RedLuz", "colores.properties");
    }

    VBox abrirColores() {
        VBox panel = tarjeta("Colores");
        panel.setPrefWidth(360);
        GridPane tabla = new GridPane();
        tabla.setHgap(15); tabla.setVgap(5);
        var controles = new LinkedHashMap<String, ColorPicker>();
        String[] claves = {"subestacion", "poste", "casa", "zona0", "zona1", "zona2", "zona3",
            "zona4", "zona5", "zona6", "zona7"};
        String[] nombres = {"Subestación", "Poste", "Casa", "Sector 1", "Sector 2", "Sector 3",
            "Sector 4", "Sector 5", "Sector 6", "Sector 7", "Sector 8"};
        for (int i = 0; i < claves.length; i++) {
            ColorPicker control = new ColorPicker(Color.web(mapa.paleta.color(claves[i])));
            control.setAccessibleText(nombres[i]);
            controles.put(claves[i], control);
            tabla.addRow(i, new Label(nombres[i]), control);
        }
        String[] clavesFijas = {"cortado", "sinLuz", "xSinLuz"};
        String[] nombresFijos = {"Tramo cortado", "Sector sin energía", "Casa sin luz (X)"};
        for (int i = 0; i < clavesFijas.length; i++) {
            String hex = mapa.paleta.color(clavesFijas[i]);
            var muestra = new javafx.scene.shape.Rectangle(18, 12, Color.web(hex));
            tabla.addRow(claves.length+i, new Label(nombresFijos[i]), new HBox(6, muestra, new Label(hex + " · fijo")));
        }
        Label aviso = new Label();
        aviso.setWrapText(true);
        Button restaurar = Reproductor.boton("Restaurar", () -> {
            Paleta original = Paleta.porDefecto();
            controles.forEach((clave, control) -> control.setValue(Color.web(original.color(clave))));
        });
        Button guardar = Reproductor.boton("Guardar", () -> {
            Paleta nueva = Paleta.porDefecto();
            controles.forEach((clave, control) -> nueva.cambiar(clave, "#" + control.getValue().toString().substring(2, 10)));
            try {
                nueva.guardar(archivoColores());
                mapa.paleta = nueva;
                mapa.refrescar();
                ventanas.getChildren().remove(panel);
            } catch (java.io.IOException e) {
                aviso.setText("No se pudieron guardar los colores: " + e.getMessage());
            }
        });
        var contenido = new ScrollPane(tabla);
        contenido.setFitToWidth(true);
        contenido.setMaxHeight(450);
        panel.getChildren().addAll(contenido, new HBox(8, restaurar, guardar), aviso);
        return panel;
    }

    void registrarPanel(String nombre, VBox panel) {
        panelesVista.put(nombre, panel);
        Button ocultar = new Button("−"), ampliar = new Button("⛶");
        ocultar.setAccessibleText("Colapsar " + nombre);
        ampliar.setAccessibleText("Maximizar o restaurar " + nombre);
        ocultar.setOnAction(e -> {
            opcionesVista.get(nombre).setSelected(false); maximizado = null; distribuir();
        });
        ampliar.setOnAction(e -> {maximizado = nombre.equals(maximizado) ? null : nombre; distribuir();});
        Region espacio = new Region(); HBox.setHgrow(espacio, Priority.ALWAYS);
        Label encabezado = new Label(nombre);
        encabezado.setMinWidth(0);
        encabezado.setTooltip(new Tooltip(nombre));
        panel.getChildren().addFirst(new HBox(5, encabezado, espacio, ocultar, ampliar));
    }
    void modoExpo(boolean activar) {
        expo = activar; maximizado = null;
        opcionesVista.forEach((nombre, opcion) ->
            opcion.setSelected(!expo || List.of("Mapa","Árbol splay",ARBOL_REAL,"Código").contains(nombre)));
        distribuir();
    }
    void distribuir() {
        raiz.setCenter(null);
        centro.getItems().clear(); izquierda.getItems().clear(); derecha.getItems().clear(); arbolesExpo.getItems().clear();
        if (maximizado != null) {raiz.setCenter(panelesVista.get(maximizado));return;}
        for (String nombre : List.of("Mapa","Eventos","Bitácora"))
            if (opcionesVista.get(nombre).isSelected()) izquierda.getItems().add(panelesVista.get(nombre));
        for (String nombre : List.of("Árbol splay", ARBOL_REAL))
            if (opcionesVista.get(nombre).isSelected()) arbolesExpo.getItems().add(panelesVista.get(nombre));
        if (!arbolesExpo.getItems().isEmpty()) derecha.getItems().add(arbolesExpo);
        arbolesExpo.setDividerPositions(.5);
        Platform.runLater(() -> arbolesExpo.setDividerPositions(.5));
        for (String nombre : List.of("Código","Pasos"))
            if (opcionesVista.get(nombre).isSelected()) derecha.getItems().add(panelesVista.get(nombre));
        if (!izquierda.getItems().isEmpty()) centro.getItems().add(izquierda);
        if (!derecha.getItems().isEmpty()) centro.getItems().add(derecha);
        raiz.setCenter(centro);
        centro.setDividerPositions(expo ? .48 : .53);
        izquierda.setDividerPositions(.68,.86);
        derecha.setDividerPositions(expo ? .49 : .35,.74);
    }
    void tema(boolean claro) {
        String css = getClass().getResource("/redluz/app/recursos/estilos/claro.css").toExternalForm();
        escena.getStylesheets().remove(css);
        if (claro) escena.getStylesheets().add(css);
        mapa.claro = claro; reproductor.arbol.claro = claro;
        reproductor.arbolReal.claro = claro;
        mapa.dibuja(); reproductor.arbol.dibujar(); reproductor.arbolReal.dibujar();
    }
    MenuButton menuArchivo() {
        MenuButton menu = new MenuButton("Archivo");
        MenuItem nuevo = new MenuItem("Nuevo");
        nuevo.setOnAction(e -> {
            selector.setValue(null);
            reiniciarHistorial(); poner(ServicioRed.nueva());
            ventana.setTitle("RedLuz FX · Circuito nuevo");
        });
        MenuItem abrir = new MenuItem("Abrir…");
        abrir.setOnAction(e -> dialogoCircuito(false));
        MenuItem guardar = new MenuItem("Guardar…");
        guardar.setOnAction(e -> dialogoCircuito(true));
        Menu plantillas = new Menu("Escenarios");
        for (String id : ServicioRed.escenarios()) {
            MenuItem item = new MenuItem(id);
            item.setOnAction(e -> {
                if (id.equals(selector.getValue())) cargar(id);
                else selector.setValue(id);
            });
            plantillas.getItems().add(item);
        }
        MenuItem importar = new MenuItem("Abrir escenario CSV…");
        importar.setOnAction(e -> abrirCsv());
        menu.getItems().addAll(nuevo, abrir, importar, guardar, new SeparatorMenuItem(), plantillas);
        return menu;
    }
    void dialogoCircuito(boolean guardar) {
        FileChooser elegir = new FileChooser();
        elegir.setTitle(guardar ? "Guardar circuito" : "Abrir circuito");
        elegir.getExtensionFilters().add(new FileChooser.ExtensionFilter("Circuito RedLuz (*.redluz.json)", "*.redluz.json"));
        if (guardar) elegir.setInitialFileName("circuito.redluz.json");
        var archivo = guardar ? elegir.showSaveDialog(ventana) : elegir.showOpenDialog(ventana);
        if (archivo == null) return;
        try {
            Path ruta = archivo.toPath();
            if (guardar) {
                if (!ruta.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".redluz.json"))
                    ruta = ruta.resolveSibling(ruta.getFileName() + ".redluz.json");
                Files.writeString(ruta, servicio.exportarJson());
                ventana.setTitle("RedLuz FX · " + ruta.getFileName());
                ultima = "Guardado " + ruta.getFileName();
                actualizar();
            } else abrirCircuito(ruta);
        } catch (Exception error) {
            var dialogo = new Alert(Alert.AlertType.ERROR,
                (guardar ? "No se pudo guardar: " : "No se pudo abrir: ") + error.getMessage());
            dialogo.initOwner(ventana); dialogo.showAndWait();
        }
    }
    void abrirCsv() {
        FileChooser elegir = new FileChooser();
        elegir.setTitle("Abrir CSV del escenario · selecciona nodos.csv");
        elegir.getExtensionFilters().add(new FileChooser.ExtensionFilter("Archivos CSV", "*.csv"));
        var archivo = elegir.showOpenDialog(ventana);
        if (archivo == null) return;
        try {
            Path directorio = archivo.toPath().getParent();
            Path eventosCsv = directorio.resolve("eventos.csv");
            ServicioRed importada = ServicioRed.desdeCsv(Files.readString(archivo.toPath()),
                Files.readString(directorio.resolve("tramos.csv")),
                Files.exists(eventosCsv) ? Files.readString(eventosCsv) : "");
            selector.setValue(null); reiniciarHistorial(); poner(importada);
            escenario.setText("Escenario CSV · " + directorio.getFileName());
            ventana.setTitle("RedLuz FX · " + directorio.getFileName());
        } catch (Exception error) {
            var dialogo = new Alert(Alert.AlertType.ERROR, "Selecciona nodos.csv junto a tramos.csv y, si existe, eventos.csv. " + error.getMessage());
            dialogo.initOwner(ventana); dialogo.showAndWait();
        }
    }
    void abrirCircuito(Path ruta) throws java.io.IOException {
        ServicioRed abierta = ServicioRed.importarJson(Files.readString(ruta));
        selector.setValue(null); reiniciarHistorial(); poner(abierta);
        escenario.setText("Circuito abierto · " + ruta.getFileName());
        ventana.setTitle("RedLuz FX · " + ruta.getFileName());
        ultima = "Abierto " + ruta.getFileName();
        actualizar();
    }
    static Label titulo(String s){Label l=new Label(s);l.getStyleClass().add("titulo");return l;}
    void cargar(String id){
        reiniciarHistorial(); poner(ServicioRed.escenario(id));
        ventana.setTitle("RedLuz FX · " + servicio.nombre());
    }
    void poner(ServicioRed s){
        servicio=s;siguiente=0;ultima="Sin operaciones";escenario.setText(s.nombre());escenario.getStyleClass().setAll("titulo");
        reproductor.pasos(List.of(),false);mapa.red(s);eventos.getItems().setAll(s.eventosEscenario().stream().map(e->String.join("   ",e).strip()).toList());
        actualizar();
    }
    void siguienteEvento(){
        if(siguiente>=servicio.eventosEscenario().size())return;
        String[] e=servicio.eventosEscenario().get(siguiente);
        var r=operar(e[0],e[1],e[2],e[3]);
        eventos.getItems().set(siguiente,e[0]+"  "+e[1]+" "+e[2]+"  → "+r.respuesta);
        eventos.getSelectionModel().select(siguiente);eventos.scrollTo(siguiente++);
    }
    ResultadoOperacion operar(String op,String a,String b,String km){
        Edicion antes = List.of("CONECTAR","CORTAR").contains(op) ? new Edicion(servicio.exportarJson(), siguiente) : null;
        var r = servicio.ejecutar(op, a, b, km);
        if (antes != null && "OK".equals(r.respuesta)) guardarEdicion(antes);
        registrar(op, r);
        return r;
    }
    VBox tarjeta(String nombre) {
        VBox panel = new VBox(10);
        panel.getStyleClass().addAll("panel", "tarjeta");
        panel.setPrefWidth(360);
        Label titulo = titulo(nombre);
        Region espacio = new Region(); HBox.setHgrow(espacio, Priority.ALWAYS);
        Button cerrar = new Button("✕");
        cerrar.setOnAction(e -> ventanas.getChildren().remove(panel));
        HBox cabecera = new HBox(8, titulo, espacio, cerrar);
        double[] inicio = new double[2];
        cabecera.setOnMousePressed(e -> {
            inicio[0] = e.getSceneX() - panel.getLayoutX();
            inicio[1] = e.getSceneY() - panel.getLayoutY();
            panel.toFront();
        });
        cabecera.setOnMouseDragged(e -> panel.relocate(
            Math.clamp(e.getSceneX() - inicio[0], 0, Math.max(0, ventanas.getWidth() - panel.getWidth())),
            Math.clamp(e.getSceneY() - inicio[1], 0, Math.max(0, ventanas.getHeight() - panel.getHeight()))));
        panel.getChildren().add(cabecera);
        ventanas.getChildren().add(panel);
        panel.relocate(26 + ventanas.getChildren().size() * 18, 68 + ventanas.getChildren().size() * 14);
        return panel;
    }
    TextField campoNodo(String etiqueta) {
        TextField campo = new TextField();
        campo.setPromptText(etiqueta);
        ContextMenu sugerencias = new ContextMenu();
        campo.focusedProperty().addListener((o, antes, foco) -> {
            if (foco) campoMapa = campo;
            else sugerencias.hide();
        });
        campo.textProperty().addListener((o, antes, texto) -> {
            sugerencias.getItems().clear();
            if (!campo.isFocused() || texto.isBlank()) { sugerencias.hide(); return; }
            servicio.nodos().stream().map(ServicioRed.NodoVista::id)
                .filter(id -> id.toUpperCase(Locale.ROOT).contains(texto.toUpperCase(Locale.ROOT)))
                .filter(id -> !id.equals(texto)).limit(7).forEach(id -> {
                    MenuItem opcion = new MenuItem(id);
                    opcion.setOnAction(e -> campo.setText(id));
                    sugerencias.getItems().add(opcion);
                });
            if (sugerencias.getItems().isEmpty()) sugerencias.hide();
            else if (!sugerencias.isShowing()) sugerencias.show(campo, javafx.geometry.Side.BOTTOM, 0, 0);
        });
        return campo;
    }
    private static String nombreOperacion(String op) {
        return switch (op) {
            case "CONECTAR" -> "Conectar tramo";
            case "CORTAR" -> "Cortar tramo";
            case "LUZ" -> "¿Tiene luz?";
            case "RUTA" -> "Ruta a la fuente";
            case "ZONA" -> "¿Misma zona?";
            case "NODO" -> "Agregar nodo";
            default -> "Afectados";
        };
    }

    private record ControlesOperacion(TextField a, TextField b, TextField km, Button ejecutar) {}

    VBox abrirOperacion(String op) {
        VBox panel = tarjeta(nombreOperacion(op));
        TextField a = campoNodo(op.equals("NODO") ? "ej.: P_N1" : "ej.: P_A01");
        TextField b = campoNodo("ej.: P_A02");
        TextField km = new TextField(); km.setPromptText("ej.: 0.25 (opcional)");
        ComboBox<String> tipo = new ComboBox<>(); tipo.getItems().setAll("SUBESTACION","POSTE","CLIENTE");
        tipo.setValue("POSTE");
        tipo.setTooltip(new Tooltip("Selecciona el tipo de nodo, ej.: POSTE"));
        List<Control> campos = switch (op) {
            case "CONECTAR" -> List.of(a, b, km);
            case "CORTAR", "ZONA" -> List.of(a, b);
            case "LUZ", "RUTA" -> List.of(a);
            case "NODO" -> List.of(a, tipo);
            default -> List.of();
        };
        List<String> etiquetas = CamposOperacion.etiquetas(op);
        if (!etiquetas.isEmpty()) {
            GridPane filas = new GridPane();
            filas.getStyleClass().add("campos-operacion");
            filas.setHgap(12);
            filas.setVgap(8);
            for (int i = 0; i < etiquetas.size(); i++) {
                Control campo = campos.get(i);
                Label etiqueta = new Label(etiquetas.get(i));
                etiqueta.setLabelFor(campo);
                campo.setMaxWidth(Double.MAX_VALUE);
                GridPane.setHgrow(campo, Priority.ALWAYS);
                filas.addRow(i, etiqueta, campo);
            }
            panel.getChildren().add(filas);
        }
        Button ejecutar = new Button("Ejecutar"); ejecutar.getStyleClass().add("principal");
        Label respuesta = new Label("Respuesta: —"), algoritmo = new Label("Algoritmo: —");
        Label costo = new Label("Complejidad: —"), tiempo = new Label("Tiempo de máquina: —"), pasos = new Label("Pasos: —");
        respuesta.setWrapText(true); algoritmo.setWrapText(true); costo.setWrapText(true);
        ScrollPane detalle = new ScrollPane(new VBox(6,respuesta,algoritmo,costo,tiempo,pasos));
        detalle.setFitToWidth(true); detalle.setPrefViewportHeight(118);
        Button animacion = new Button("Ver animación");
        animacion.setDisable(true);
        panel.getChildren().addAll(new HBox(8, ejecutar, animacion), detalle);
        ejecutar.setOnAction(e -> ejecutarFormulario(op, a.getText().strip(), b.getText().strip(),
            km.getText().strip(), tipo.getValue(), r -> {
                respuesta.setText("Respuesta: " + r.respuesta);
                algoritmo.setText("Algoritmo: " + r.algoritmo);
                costo.setText("Complejidad: " + r.complejidad);
                tiempo.setText(String.format(Locale.ROOT,"Tiempo de máquina: %.3f ms", r.nanos / 1e6));
                pasos.setText("Pasos: " + r.pasos.size());
                animacion.setDisable(r.pasos.isEmpty());
                animacion.setOnAction(ev -> reproductor.pasos(r.pasos,true));
            }));
        panel.setUserData(new ControlesOperacion(a, b, km, ejecutar));
        return panel;
    }
    void ejecutarFormulario(String op, String a, String b, String km, String tipo,
                            java.util.function.Consumer<ResultadoOperacion> mostrar) {
        if (op.equals("NODO")) {
            Edicion antes = new Edicion(servicio.exportarJson(), siguiente);
            var r = servicio.agregarNodo(a, tipo, .53, .48);
            if ("OK".equals(r.respuesta)) guardarEdicion(antes);
            registrar(op, r);
            mostrar.accept(r);
        } else if (op.equals("CORTAR")) {
            confirmarCorte(a, b, () -> mostrar.accept(operar(op, a, b, km)));
        } else mostrar.accept(operar(op, a, b, km));
    }
    VBox editor() {
        FlowPane controles = new FlowPane(7, 5);
        kmEditor.setPrefColumnCount(4);
        for (String tipo : List.of("SUBESTACION","POSTE","CLIENTE")) {
            var icono = new javafx.scene.canvas.Canvas(24, 22);
            Mapa.dibujarIcono(icono.getGraphicsContext2D(), tipo, 12, 11, 8, Color.web("#55b9be"));
            ToggleButton boton = new ToggleButton(switch(tipo) {
                case "SUBESTACION" -> "Subestación"; case "POSTE" -> "Poste"; default -> "Casa";
            }, icono);
            boton.setToggleGroup(herramientas);
            boton.setOnAction(e -> {
                tipoInsercion = boton.isSelected() ? tipo : null;
                mapa.herramienta = "seleccionar";
                avisoEditor.setText(tipoInsercion == null ? "" : "Haz clic en un espacio del mapa");
            });
            controles.getChildren().add(boton);
        }
        for (String modo : List.of("Conectar", "Mover", "Eliminar")) {
            ToggleButton boton = new ToggleButton(modo);
            boton.setToggleGroup(herramientas);
            boton.setOnAction(e -> {
                tipoInsercion = null;
                mapa.herramienta = boton.isSelected() ? modo.toLowerCase(Locale.ROOT) : "seleccionar";
                avisoEditor.setText(boton.isSelected() ? switch(modo) {
                    case "Conectar" -> "Arrastra desde un nodo hasta otro";
                    case "Mover" -> "Arrastra un nodo a su nueva posición";
                    default -> "Selecciona el nodo que deseas eliminar";
                } : "");
            });
            controles.getChildren().add(boton);
        }
        controles.getChildren().addAll(new Label("km"), kmEditor);
        botonDeshacer.setOnAction(e -> restaurar(deshacer, rehacer));
        botonRehacer.setOnAction(e -> restaurar(rehacer, deshacer));
        controles.getChildren().addAll(botonDeshacer, botonRehacer);
        actualizarHistorial();
        mapa.prepararMovimiento = this::guardarEdicion;
        mapa.pulsarFondo = (x,y) -> {
            if (tipoInsercion != null) insertarNodo(tipoInsercion,x,y);
        };
        mapa.conectar = (a,b) -> {
            var r = operar("CONECTAR",a,b,kmEditor.getText().strip());
            avisoEditor.setText(r.respuesta);
        };
        mapa.pulsarTramo = t -> {
            if (servicio.tramos().stream().noneMatch(a -> a[0].equals(t[0]) && a[1].equals(t[1]))) {
                avisoEditor.setText("El tramo ya está abierto");
                return;
            }
            VBox panel = tarjeta(t[0]+" — "+t[1]);
            Button cortar = new Button("Cortar tramo");
            cortar.setOnAction(e -> {
                ventanas.getChildren().remove(panel);
                confirmarCorte(t[0],t[1], () -> operar("CORTAR",t[0],t[1],""));
            });
            panel.getChildren().addAll(new Label(t[2] + " km"), cortar);
        };
        return new VBox(5, controles, avisoEditor);
    }
    void guardarEdicion() { guardarEdicion(new Edicion(servicio.exportarJson(), siguiente)); }
    void guardarEdicion(Edicion estado) {
        deshacer.push(estado);
        if (deshacer.size() > 40) deshacer.removeLast();
        rehacer.clear(); actualizarHistorial();
    }
    void actualizarHistorial() {
        botonDeshacer.setDisable(deshacer.isEmpty());
        botonRehacer.setDisable(rehacer.isEmpty());
    }
    void restaurar(Deque<Edicion> origen, Deque<Edicion> destino) {
        if (origen.isEmpty()) return;
        Edicion actual = new Edicion(servicio.exportarJson(), siguiente);
        Edicion anterior = origen.pop();
        ServicioRed red = ServicioRed.importarJson(anterior.json());
        poner(red);
        siguiente = Math.min(anterior.evento(), red.eventosEscenario().size());
        if (siguiente > 0) eventos.getSelectionModel().select(siguiente-1);
        destino.push(actual);
        actualizarHistorial();
    }
    void reiniciarHistorial() {
        deshacer.clear(); rehacer.clear(); actualizarHistorial();
    }
    void insertarNodo(String tipo, double x, double y) {
        String prefijo = tipo.substring(0,1) + "_N";
        int numero = 1;
        while (servicio.posicion(prefijo + numero) != null) numero++;
        Edicion antes = new Edicion(servicio.exportarJson(), siguiente);
        var r = servicio.agregarNodo(prefijo + numero, tipo, x, y);
        if ("OK".equals(r.respuesta)) guardarEdicion(antes);
        registrar("NODO",r);
        avisoEditor.setText(prefijo + numero + " · " + r.respuesta);
    }
    void eliminarNodo(String id) {
        var cortes = servicio.tramos().stream().filter(t -> t[0].equals(id) || t[1].equals(id)).toList();
        confirmar("Eliminar " + id, "Eliminar", () -> servicio.vistaPrevia(cortes,id), () -> {
            guardarEdicion();
            poner(servicio.sinNodo(id));
            avisoEditor.setText(id + " eliminado");
        });
    }
    void confirmarCorte(String a, String b, Runnable cortar) {
        if (servicio.tramos().stream().noneMatch(t ->
                (t[0].equals(a) && t[1].equals(b)) || (t[0].equals(b) && t[1].equals(a)))) {
            cortar.run();
            return;
        }
        confirmar("Cortar " + a + " — " + b, "Cortar", () -> servicio.vistaPreviaCorte(a,b), cortar);
    }
    void confirmar(String titulo, String verbo, java.util.function.Supplier<VistaPrevia> previa, Runnable continuar) {
        VBox panel = tarjeta(titulo);
        Pane bloqueo = new Pane();
        bloqueo.setStyle("-fx-background-color: #050a1380;");
        ventanas.getChildren().add(ventanas.getChildren().indexOf(panel), bloqueo);
        bloqueo.prefWidthProperty().bind(ventanas.widthProperty());
        bloqueo.prefHeightProperty().bind(ventanas.heightProperty());
        var afectados = previa.get().afectados;
        Label cantidad = new Label(afectados.size() + " clientes perderían la luz");
        ListView<String> listado = new ListView<>();
        listado.getItems().setAll(afectados);
        listado.setPlaceholder(new Label("Ningún cliente perdería la luz"));
        listado.setPrefHeight(150);
        Button aceptar = new Button(verbo), cancelar = new Button("Cancelar");
        aceptar.getStyleClass().add("principal");
        Runnable cerrar = () -> ventanas.getChildren().removeAll(panel, bloqueo);
        ((Button)((HBox)panel.getChildren().getFirst()).getChildren().getLast()).setOnAction(e -> cerrar.run());
        cancelar.setOnAction(e -> cerrar.run());
        aceptar.setOnAction(e -> { cerrar.run(); continuar.run(); });
        panel.getChildren().addAll(cantidad, listado, new HBox(8, cancelar, aceptar));
    }
    void registrar(String op, ResultadoOperacion r) {
        bitacora.getItems().addFirst(op + " · " + r.respuesta + " · " + r.algoritmo + String.format(Locale.ROOT," · %.3f ms",r.nanos/1e6));
        if (bitacora.getItems().size() > 200) bitacora.getItems().removeLast();
        ultima = op + " · " + r.respuesta;
        actualizar();
        reproductor.pasos(r.pasos,true);
    }
    void probarVentana(String op, String id) {
        VBox panel = abrirOperacion(op);
        ControlesOperacion control = (ControlesOperacion) panel.getUserData();
        control.a().setText(id);
        control.ejecutar().fire();
    }
    void actualizar(){
        estado.setText(servicio.numeroNodos()+" nodos   ·   "+servicio.tramos().size()+" tramos activos   ·   "+servicio.numeroSinLuz()+" clientes sin luz   ·   "+ultima);
        mapa.refrescar();
    }
    void capturas(Path carpeta)throws Exception{
        guardarCaptura(carpeta,"f0_inicio");
        double[] fuenteMagdalena=servicio.posicion("S_SIM");
        mapa.zoom(1.12,mapa.x(fuenteMagdalena[0]),mapa.y(fuenteMagdalena[1]));
        guardarCaptura(carpeta,"f1_iconos_magdalena");
        cargar("respaldo");guardarCaptura(carpeta,"f1_iconos_respaldo");
        cargar("magdalena");superficie.layout();mapa.ajustar();
        double[] fuente=servicio.posicion("S_SIM");
        mapa.zoom(3,mapa.x(fuente[0]),mapa.y(fuente[1]));
        guardarCaptura(carpeta,"f1_zoom");
        mapa.ajustar();
        operar("CORTAR","P_A02","P_A03","");reproductor.saltoMedio();guardarCaptura(carpeta,"f2_paso_corte");
        operar("CONECTAR","P_A02","P_A03","0.07783645");reproductor.saltoMedio();guardarCaptura(carpeta,"f2_paso_conectar");
        cargar("magdalena");
        probarVentana("LUZ", "C_A06_1");
        guardarCaptura(carpeta, "f3_luz");
        ventanas.getChildren().clear();
        operar("CORTAR", "P_A02", "P_A03", "");
        probarVentana("AFECTADOS", "");
        guardarCaptura(carpeta, "f3_afectados");
        ventanas.getChildren().clear();
        cargar("magdalena");
        confirmarCorte("P_A02", "P_A03", () -> operar("CORTAR", "P_A02", "P_A03", ""));
        guardarCaptura(carpeta, "f4_confirmar_corte");
        ventanas.getChildren().clear();
        cargar("magdalena"); insertarNodo("POSTE", .58, .52);
        guardarCaptura(carpeta, "f5_editor");
        Path temporal = Files.createTempDirectory("redluz-captura-");
        Path circuito = temporal.resolve("Circuito-Magdalena.redluz.json");
        try {
            Files.writeString(circuito, servicio.exportarJson());
            abrirCircuito(circuito);
            guardarCaptura(carpeta, "f6_archivo_abierto");
        } finally {
            Files.deleteIfExists(circuito);
            Files.deleteIfExists(temporal);
        }
        cargar("magdalena");
        siguienteEvento(); reproductor.saltoMedio(); modoExpo(true);
        guardarCaptura(carpeta, "f7_vistas");
        tema(true); guardarCaptura(carpeta, "f7_tema_claro");

        tema(false);
        cargar("magdalena");
        mapa.paleta = Paleta.porDefecto();
        maximizado = "Mapa"; distribuir();
        superficie.applyCss(); superficie.layout(); mapa.ajustar();
        guardarCaptura(carpeta, "f9_iconos_grandes");
        operar("CORTAR", "P_A08", "C_A08_1", "");
        reproductor.pausa(); mapa.foco = List.of();
        double[] poste = servicio.posicion("P_A08"), casa = servicio.posicion("C_A08_2");
        mapa.enfocar((poste[0]+casa[0])/2, (poste[1]+casa[1])/2, 5);
        guardarCaptura(carpeta, "f9_corte_a08");

        selector.setValue("ciudad");
        operar("CORTAR", "P0201", "P0301", "");
        reproductor.pausa(); mapa.foco = List.of(); mapa.ajustar();
        guardarCaptura(carpeta, "f9_ciudad_sectores");
        abrirColores();
        guardarCaptura(carpeta, "f9_colores");
        ventanas.getChildren().clear();

        selector.setValue("magdalena");
        operar("CORTAR", "P_A02", "P_A03", "");
        reproductor.saltoMedio();
        maximizado = "Árbol splay"; distribuir();
        guardarCaptura(carpeta, "f9_arbol_splay_grande");
        maximizado = ARBOL_REAL; distribuir();
        guardarCaptura(carpeta, "f9_arbol_real");

        maximizado = "Mapa"; distribuir();
        VBox conectar = abrirOperacion("CONECTAR");
        ControlesOperacion campos = (ControlesOperacion) conectar.getUserData();
        campos.a().setText("P_A02");
        campos.b().setText("P_A03");
        campos.km().setText("0.07783645");
        campos.ejecutar().fire();
        reproductor.pausa();
        guardarCaptura(carpeta, "f10_conectar_etiquetas");
        ventanas.getChildren().remove(conectar);

        abrirOperacion("CORTAR").relocate(35, 105);
        abrirOperacion("LUZ").relocate(415, 105);
        abrirOperacion("ZONA").relocate(795, 105);
        guardarCaptura(carpeta, "f10_ventanas_etiquetas");
    }
    void guardarCaptura(Path carpeta,String nombre)throws Exception{
        superficie.applyCss();superficie.layout();mapa.dibuja();
        var img=escena.snapshot(null);
        int w=(int)img.getWidth(),h=(int)img.getHeight();
        var buf=new BufferedImage(w,h,BufferedImage.TYPE_INT_ARGB);
        int[] pix=new int[w*h];
        img.getPixelReader().getPixels(0,0,w,h,javafx.scene.image.PixelFormat.getIntArgbInstance(),pix,0,w);
        buf.setRGB(0,0,w,h,pix,0,w);
        Files.createDirectories(carpeta);
        ImageIO.write(buf,"png",carpeta.resolve(nombre+".png").toFile());
    }
}
