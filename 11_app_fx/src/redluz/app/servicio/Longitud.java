package redluz.app.servicio;

final class Longitud {
    private Longitud(){}
    static String calcular(ServicioRed.NodoVista a,ServicioRed.NodoVista b,String campo){
        if(a==null||b==null||a.lat()==null||a.lon()==null||b.lat()==null||b.lon()==null)return campo;
        double km=redluz.modelo.Geo.haversineKm(a.lat(),a.lon(),b.lat(),b.lon());
        return String.valueOf(Math.max(1,Math.round(km*1000))/1000.0);
    }
}
