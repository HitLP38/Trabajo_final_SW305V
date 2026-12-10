package redluz.app.servicio;

import java.util.*;
import java.util.stream.Collectors;

final class CircuitoJson {
    private CircuitoJson(){}

    static String escribir(ServicioRed s,String eventos){
        String nodos=s.nodos().stream().map(n->"{\"id\":"+q(n.id())+",\"tipo\":"+q(n.tipo())+
            ",\"x\":"+n.x()+",\"y\":"+n.y()+",\"lat\":"+n.lat()+",\"lon\":"+n.lon()+"}").collect(Collectors.joining(",\n    "));
        return "{\n  \"formato\":\"redluz-v3\",\n  \"nombre\":"+q(s.nombre())+",\n  \"nodos\":[\n    "+nodos+
           "\n  ],\n  \"tramos\":"+tramos(s.tramos())+",\n  \"abiertos\":"+tramos(s.abiertos())+
           ",\n  \"eventos\":"+q(eventos)+"\n}\n";
    }
    private static String tramos(List<String[]> lista){
        return lista.stream().map(t->"{\"a\":"+q(t[0])+",\"b\":"+q(t[1])+",\"km\":"+t[2]+"}")
            .collect(Collectors.joining(",","[","]"));
    }
    private static String q(String s){
        var b=new StringBuilder("\"");
        for(char c:s.toCharArray())switch(c){
            case '"'->b.append("\\\"");
            case '\\'->b.append("\\\\");
            case '\n'->b.append("\\n");
            case '\r'->b.append("\\r");
            case '\t'->b.append("\\t");
            default->{if(c<32)b.append(String.format("\\u%04x",(int)c));else b.append(c);}
        }
        return b.append('"').toString();
    }
    static Map<String,Object> objeto(String s){
        var p=new Lector(s);var o=p.valor(0);p.blancos();
        if(p.i!=s.length())throw p.error();
        return mapa(o);
    }
    @SuppressWarnings("unchecked")
    private static Map<String,Object> mapa(Object o){
        if(!(o instanceof Map<?,?> m))throw new IllegalArgumentException("Se esperaba un objeto JSON");
        return (Map<String,Object>)m;
    }
    static List<Map<String,Object>> filas(Map<String,Object> m,String k){
        if(!(m.get(k) instanceof List<?> l))throw new IllegalArgumentException("Falta la lista "+k);
        return l.stream().map(CircuitoJson::mapa).toList();
    }
    static String texto(Map<String,Object> m,String k){
        if(!(m.get(k) instanceof String s))throw new IllegalArgumentException("Campo inválido: "+k);
        return s;
    }
    static double numero(Map<String,Object> m,String k){
        if(!(m.get(k) instanceof Double d)||!Double.isFinite(d))throw new IllegalArgumentException("Campo inválido: "+k);
        return d;
    }
    private static final class Lector {
        final String s;
        int i;
        Lector(String s){this.s=Objects.requireNonNull(s);}
        void blancos(){while(i<s.length()&&Character.isWhitespace(s.charAt(i)))i++;}
        IllegalArgumentException error(){return new IllegalArgumentException("JSON inválido en posición "+(i+1));}
        boolean toma(char c){blancos();if(i<s.length()&&s.charAt(i)==c){i++;return true;}return false;}
        void exige(char c){if(!toma(c))throw error();}
        Object valor(int d){
            blancos();if(i>=s.length()||d>24)throw error();
            char c=s.charAt(i);
            if(c=='"')return cadena();
            if(toma('{')){
                var m=new LinkedHashMap<String,Object>();
                if(toma('}'))return m;
                do{blancos();String k=cadena();exige(':');m.put(k,valor(d+1));}while(toma(','));
                exige('}');return m;
            }
            if(toma('[')){
                var l=new ArrayList<>();
                if(toma(']'))return l;
                do{l.add(valor(d+1));}while(toma(','));
                exige(']');return l;
            }
            if(s.startsWith("null",i)){i+=4;return null;}
            int a=i;
            while(i<s.length()&&"-+0123456789.eE".indexOf(s.charAt(i))>=0)i++;
            try{double v=Double.parseDouble(s.substring(a,i));if(Double.isFinite(v))return v;}catch(NumberFormatException e){throw error();}
            throw error();
        }
        String cadena(){
            exige('"');var b=new StringBuilder();
            while(i<s.length()){
                char c=s.charAt(i++);
                if(c=='"')return b.toString();
                if(c<32)throw error();
                if(c!='\\'){b.append(c);continue;}
                if(i==s.length())throw error();
                switch(s.charAt(i++)){
                    case '"'->b.append('"');
                    case '\\'->b.append('\\');
                    case '/'->b.append('/');
                    case 'n'->b.append('\n');
                    case 'r'->b.append('\r');
                    case 't'->b.append('\t');
                    case 'b'->b.append('\b');
                    case 'f'->b.append('\f');
                    case 'u'->{
                        if(i+4>s.length())throw error();
                        try{b.append((char)Integer.parseInt(s.substring(i,i+4),16));}catch(NumberFormatException e){throw error();}
                        i+=4;
                    }
                    default->throw error();
                }
            }
            throw error();
        }
    }
}
