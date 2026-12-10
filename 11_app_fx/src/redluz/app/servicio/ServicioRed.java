package redluz.app.servicio;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import redluz.app.traza.*;
import redluz.io.LectorCsv;
import redluz.io.Mensajes;
import redluz.modelo.*;

public final class ServicioRed {
    public record NodoVista(String id,String tipo,double x,double y,Double lat,Double lon) {}
    private final RedElectrica red=new RedElectrica();
    private final RedTrazada trazada=new RedTrazada();
    private final Map<String,NodoVista> nodos=new LinkedHashMap<>();
    private final Map<String,String[]> conocidos=new LinkedHashMap<>();
    private String nombre="Circuito nuevo";
    private String csvEventos="";
    private List<String[]> eventos=List.of();

    public RedElectrica red() {return red;}
    public RedTrazada trazada() {return trazada;}
    public List<String[]> eventosEscenario(){return eventos.stream().map(String[]::clone).toList();}
    public static List<String> escenarios(){return List.of("magdalena","ejemplo","respaldo","ciudad");}
    public static ServicioRed nueva(){return new ServicioRed();}
    public String nombre(){return nombre;}
    public List<NodoVista> nodos(){return List.copyOf(nodos.values());}
    public int numeroNodos(){return red.numeroNodos();}
    public int numeroSinLuz(){return red.clientesSinLuz().size();}
    public List<String[]> tramos(){return red.tramos().stream().map(String[]::clone).toList();}
    public List<String[]> abiertos(){
        Set<String> activos=new HashSet<>();
        for(String[] t:red.tramos())activos.add(clave(t[0],t[1]));
        return conocidos.entrySet().stream().filter(e->!activos.contains(e.getKey())).map(e->e.getValue().clone()).toList();
    }
    public String zona(String id){Ruta ruta=red.ruta(id);return ruta==null?null:ruta.subestacion;}
    public double[] posicion(String id){var n=nodos.get(id);return n==null?null:new double[]{n.x,n.y};}
    public static String recurso(String ruta){
        try(var in=ServicioRed.class.getResourceAsStream("/redluz/app/recursos/"+ruta)){
            if(in==null)throw new IllegalArgumentException("Recurso ausente: "+ruta);
            return new String(in.readAllBytes(),StandardCharsets.UTF_8);
        }catch(IOException e){throw new UncheckedIOException(e);}
    }
    public static ServicioRed escenario(String id){
        if(!escenarios().contains(id))throw new IllegalArgumentException("Escenario desconocido: "+id);
        var s=nueva();s.nombre=switch(id){case "magdalena"->"Magdalena del Mar";case "respaldo"->"Red de respaldo";case "ciudad"->"Ciudad";default->"Ejemplo";};
        String carpeta="escenarios/"+id+"/";
        s.cargarCsv(recurso(carpeta+"nodos.csv"),recurso(carpeta+"tramos.csv"),recurso(carpeta+"eventos.csv"));
        return s;
    }
    public static ServicioRed desdeCsv(String nodos,String tramos,String eventos){
        var s=nueva();s.nombre="Circuito importado";s.cargarCsv(nodos,tramos,eventos);return s;
    }
    private static List<String[]> filas(String texto){
        return texto.lines().skip(1).filter(l->!l.isBlank()).map(l->l.trim().split(LectorCsv.SEPARADOR,-1)).toList();
    }
    private void cargarCsv(String csvN,String csvT,String csvE){
        for(String[] f:filas(csvN))if(f.length>=2){
            String tipo=f[1].toUpperCase(Locale.ROOT);
            Double lat=f.length>3?LectorCsv.numero(f[2]):null,lon=f.length>3?LectorCsv.numero(f[3]):null;
            alta(f[0],tipo,0,0,lat,lon);
        }
        for(String[] f:filas(csvT))if(f.length>=2){
            String km=f.length>2?f[2]:"";
            if(km.isBlank())km=Longitud.calcular(nodos.get(f[0]),nodos.get(f[1]),"");
            conectarInicial(f[0],f[1],km);
        }
        cargarEventos(csvE);
        Distribucion.colocar(nodos,tramos());
    }
    private void cargarEventos(String texto){
        csvEventos=texto;
        eventos=filas(texto).stream().map(f->new String[]{f[0].toUpperCase(Locale.ROOT),f.length>1?f[1]:"",f.length>2?f[2]:"",f.length>3?f[3]:""}).toList();
        for(String[] e:eventos)if(e[0].equals("CONECTAR")&&LectorCsv.numero(e[3])!=null && nodos.containsKey(e[1])&&nodos.containsKey(e[2]))
            conocidos.putIfAbsent(clave(e[1],e[2]),new String[]{e[1],e[2],e[3]});
    }
    private static String clave(String a,String b){return a.compareTo(b)<0?a+"|"+b:b+"|"+a;}
    private void conectarInicial(String a,String b,String km){
        Double d=LectorCsv.numero(km);
        if(d!=null&&Double.isFinite(d)&&red.conectar(a,b,d)==RedDinamica.Resultado.OK){
            trazada.conectar(a,b,d); conocidos.put(clave(a,b),new String[]{a,b,String.valueOf(d)});
        }
    }
    private RedDinamica.Resultado alta(String id,String tipo,double x,double y,Double lat,Double lon){
        var r=red.agregarNodo(id,tipo);
        if(r==RedDinamica.Resultado.OK){
            nodos.put(id,new NodoVista(id,tipo,x,y,lat,lon));
            trazada.agregarNodo(id,tipo);
        }
        return r;
    }
    public String longitud(String a,String b,String campo){return Longitud.calcular(nodos.get(a),nodos.get(b),campo);}
    public void mover(String id,double x,double y){
       var n=nodos.get(id);if(n!=null&&Double.isFinite(x)&&Double.isFinite(y))nodos.put(id,new NodoVista(id,n.tipo,x,y,n.lat,n.lon));
    }
    public ResultadoOperacion agregarNodo(String id,String tipo,double x,double y){
        trazada.limpiarPasos();trazada.setTraza(false);
        long inicio=System.nanoTime();var r=red.agregarNodo(id,tipo);long nanos=System.nanoTime()-inicio;
        if(r==RedDinamica.Resultado.OK){
            nodos.put(id,new NodoVista(id,tipo,x,y,null,null)); trazada.setTraza(true);
            try{trazada.agregarNodo(id,tipo);}finally{trazada.setTraza(false);}
        }
        return salida("NODO",texto(r),nanos);
    }
    public ResultadoOperacion ejecutar(String op,String a,String b,String km){
        boolean repetir=Set.of("LUZ","ZONA","RUTA","AFECTADOS").contains(op);
        long inicio=System.nanoTime(),elapsed;
        int n=0;String respuesta;
        do{respuesta=evento(red,op,a,b,km);n++;elapsed=System.nanoTime()-inicio;}
        while(repetir&&elapsed<2_000_000&&n<100000);
        trazada.limpiarPasos();trazada.setTraza(true);
        try{evento(trazada,op,a,b,km);}finally{trazada.setTraza(false);}
        if(op.equals("CONECTAR")&&respuesta.equals("OK"))conocidos.put(clave(a,b),new String[]{a,b,km});
        return salida(op,respuesta,elapsed/n);
    }
    private ResultadoOperacion salida(String op,String respuesta,long nanos){
        String algoritmo=switch(op){
            case "CONECTAR"->"connected; link(a, tramo) y link(tramo, b) · makeRoot, findRoot, access y splay";
            case "CORTAR"->"cut(a, tramo) y cut(tramo, b) · makeRoot, access y splay";
            case "LUZ"->"connected(nodo, FUENTE) · findRoot, access y splay";
            case "RUTA"->"camino(FUENTE, nodo) · makeRoot y access; sumaKm, sumaTramos y maxMarca";
            case "ZONA"->"tieneLuz y ruta de ambos nodos, o connected(a, b)";
            case "AFECTADOS"->"connected(cliente, FUENTE) para cada cliente";
            default->"agregarNodo; link a FUENTE cuando es subestación";
        };
        return new ResultadoOperacion(respuesta,algoritmo,op.equals("AFECTADOS")?"O(c · log n), c = clientes":"O(log n) amortizado",Math.max(1,nanos),trazada.pasos());
    }
    public VistaPrevia vistaPreviaCorte(String a,String b){return vistaPrevia(List.<String[]>of(new String[]{a,b}),null);}
    public VistaPrevia vistaPrevia(List<String[]> cortes,String excluir){
        var antes=new HashSet<>(red.clientesSinLuz());
        var copia=new RedElectrica();
        for(var n:nodos.values()) if(!n.id.equals(excluir))copia.agregarNodo(n.id,n.tipo);
        for(var t:red.tramos())if(!t[0].equals(excluir)&&!t[1].equals(excluir))
            copia.conectar(t[0],t[1],Double.parseDouble(t[2]));
        for(var t:cortes)copia.cortar(t[0],t[1]);
        return new VistaPrevia(copia.clientesSinLuz().stream().filter(id->!antes.contains(id)).toList());
    }
    public ServicioRed sinNodo(String id){
        var s=nueva();s.nombre=nombre;
        for(var n:nodos.values())if(!n.id.equals(id))s.alta(n.id,n.tipo,n.x,n.y,n.lat,n.lon);
        for(var t:tramos())if(!t[0].equals(id)&&!t[1].equals(id))s.conectarInicial(t[0],t[1],t[2]);
        s.cargarEventos(csvEventos);
        for(var t:abiertos())if(!t[0].equals(id)&&!t[1].equals(id))s.conocidos.put(clave(t[0],t[1]),t.clone());
        return s;
    }
    /** Ejecuta un evento y devuelve el texto del resultado. */
    static String evento(RedDinamica red, String evento, String a, String b, String km) {
        switch (evento) {
            case "CONECTAR": {
                Double valor = LectorCsv.numero(km);
                if (valor == null) {
                    return "ERROR: km inválido";
                }
                return texto(red.conectar(a, b, valor));
            }
            case "CORTAR":
                return texto(red.cortar(a, b));
            case "LUZ":
                if (!red.existeNodo(a)) {
                    return "ERROR: nodo desconocido";
                }
                return red.tieneLuz(a) ? "CON LUZ" : "SIN LUZ";
            case "RUTA": {
                if (!red.existeNodo(a)) {
                    return "ERROR: nodo desconocido";
                }
                Ruta r = red.ruta(a);
                return (r == null) ? "SIN LUZ"
                        : String.format(Locale.US, "desde %s: %.2f km, %d tramos", r.subestacion, r.km, r.tramos);
            }
            case "AFECTADOS": {
                // Clientes sin luz en este momento (p. ej. tras un corte programado).
                List<String> sinLuz = red.clientesSinLuz();
                if (sinLuz.isEmpty()) {
                    return "0 clientes sin luz";
                }
                int mostrar = Math.min(5, sinLuz.size());
                String lista = String.join(", ", sinLuz.subList(0, mostrar));
                return sinLuz.size() + " clientes sin luz: " + lista + (sinLuz.size() > mostrar ? ", …" : "");
            }
            case "ZONA":
                return red.mismaZona(a, b) ? "MISMA ZONA" : "ZONAS DISTINTAS";
            default:
                return "ERROR: evento desconocido '" + evento + "'";
        }
    }

    private static String texto(RedDinamica.Resultado r) {
        if (r == RedDinamica.Resultado.OK) {
            return "OK";
        }
        String mensaje = Mensajes.de(r);
        return mensaje.startsWith("RECHAZADO") ? mensaje : "ERROR: " + mensaje;
    }

    public String exportarJson(){return CircuitoJson.escribir(this,csvEventos);}
    public static ServicioRed importarJson(String json){
        var m=CircuitoJson.objeto(json);
        if(!"redluz-v3".equals(m.get("formato")))throw new IllegalArgumentException("Formato RedLuz no reconocido");
        var s=nueva();s.nombre=CircuitoJson.texto(m,"nombre");
        for(var n:CircuitoJson.filas(m,"nodos"))
            s.alta(CircuitoJson.texto(n,"id"),CircuitoJson.texto(n,"tipo"),CircuitoJson.numero(n,"x"),CircuitoJson.numero(n,"y"),(Double)n.get("lat"),(Double)n.get("lon"));
        for(var t:CircuitoJson.filas(m,"tramos"))
            s.conectarInicial(CircuitoJson.texto(t,"a"),CircuitoJson.texto(t,"b"),String.valueOf(CircuitoJson.numero(t,"km")));
        s.cargarEventos(CircuitoJson.texto(m,"eventos"));
        for(var t:CircuitoJson.filas(m,"abiertos")){
            var a=CircuitoJson.texto(t,"a");var b=CircuitoJson.texto(t,"b");
            if(s.nodos.containsKey(a)&&s.nodos.containsKey(b))s.conocidos.put(clave(a,b),new String[]{a,b,String.valueOf(CircuitoJson.numero(t,"km"))});
        }
        return s;
    }
}
