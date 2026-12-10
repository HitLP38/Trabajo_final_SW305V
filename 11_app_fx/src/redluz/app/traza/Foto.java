package redluz.app.traza;

import java.util.List;

/** Fotografía inmutable del splay. La profundidad se acota para la animación. */
public final class Foto {
    public final String etiqueta,tipo,pathParent;
    public final double km,sumaKm;
    public final int sumaTramos,maxMarca,destacado;
    public final boolean invertido;
    public final Foto izq,der;

    Foto(NodoT n,List<NodoT> focos,int[] presupuesto,boolean raiz) {
        presupuesto[0]--;
        etiqueta=n.etiqueta;
        tipo=n.cuentaTramo!=0?"tramo":etiqueta.startsWith("FUENTE")?"virtual":"vertice";
        pathParent=raiz && n.padre!=null?n.padre.etiqueta:null;
        km=n.km; sumaKm=n.sumaKm; sumaTramos=n.sumaTramos;
        maxMarca=n.maxMarca; destacado=focos.indexOf(n)+1; invertido=n.invertido;
        izq=copiar(n.izq,focos,presupuesto,false);
        der=copiar(n.der,focos,presupuesto,false);
    }
    static Foto copiar(NodoT n,List<NodoT> focos,int[] presupuesto,boolean raiz) {
        return n==null || presupuesto[0]==0?null:new Foto(n,focos,presupuesto,raiz);
    }
}
