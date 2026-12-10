package redluz.app.servicio;
import java.util.*;

final class Distribucion {
    private Distribucion(){}
    static void colocar(Map<String,ServicioRed.NodoVista> nodos,List<String[]> tramos){
        if(!nodos.isEmpty() && nodos.values().stream().allMatch(n->n.lat()!=null&&n.lon()!=null)){
            double lat=nodos.values().stream().mapToDouble(ServicioRed.NodoVista::lat).average().orElse(0);
            double lon=nodos.values().stream().mapToDouble(ServicioRed.NodoVista::lon).average().orElse(0);
            nodos.replaceAll((id,n)->new ServicioRed.NodoVista(id,n.tipo(),(n.lon()-lon)*111.32*Math.cos(Math.toRadians(lat)),(lat-n.lat())*110.574,n.lat(),n.lon()));
            return;
        }
        Map<String,List<String>> vecinos=new LinkedHashMap<>();
        for(String id:nodos.keySet())vecinos.put(id,new ArrayList<>());
        for(var t:tramos){vecinos.get(t[0]).add(t[1]);vecinos.get(t[1]).add(t[0]);}
        List<String> orden=new ArrayList<>(nodos.keySet());
        orden.sort(Comparator.comparing(id->!nodos.get(id).tipo().equals("SUBESTACION")));
        Set<String> vistos=new HashSet<>();
        double[] x={0};
        for(String id:orden)if(!vistos.contains(id)){situar(id,0,vecinos,nodos,vistos,x);x[0]++;}
    }
    private static double situar(String id,int nivel,Map<String,List<String>> vecinos,Map<String,ServicioRed.NodoVista> nodos,Set<String> vistos,double[] x){
        vistos.add(id);
        double suma=0;int n=0;
        for(String sig:vecinos.get(id))if(!vistos.contains(sig)){suma+=situar(sig,nivel+1,vecinos,nodos,vistos,x);n++;}
        double px=n==0?x[0]++:suma/n;
        var dato=nodos.get(id);
        nodos.put(id,new ServicioRed.NodoVista(id,dato.tipo(),px,nivel*1.35,dato.lat(),dato.lon()));
        return px;
    }
}
