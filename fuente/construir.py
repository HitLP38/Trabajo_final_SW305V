# Arma RedLuz_App_v2.html (un solo archivo, offline) con el motor, la interfaz,
# el código Java de la v1 y los CSV de los escenarios.
import json, sys, os
raiz = sys.argv[1]          # carpeta raíz del repo (la que tiene 06_codigo)
esc_v2 = sys.argv[2]        # carpeta con respaldo/ y ciudad/
salida = sys.argv[3]
aqui = os.path.dirname(os.path.abspath(__file__))
leer = lambda p: open(p, encoding="utf-8").read().replace("\r\n", "\n")
src = os.path.join(raiz, "06_codigo", "src", "redluz")
java = {
    "LinkCutTree": leer(os.path.join(src, "motor", "LinkCutTree.java")),
    "Nodo": leer(os.path.join(src, "motor", "Nodo.java")),
    "RedElectrica": leer(os.path.join(src, "modelo", "RedElectrica.java")),
}
def esc(carpeta):
    return {k: leer(os.path.join(carpeta, k + ".csv")) for k in ("nodos", "tramos", "eventos")}
d = os.path.join(raiz, "06_codigo", "datos")
escenarios = [
    dict(id="magdalena", nombre="Magdalena del Mar · cortes programados (caso real)", **esc(os.path.join(d, "caso_real")),
         descripcion="Avisos reales de Pluz Energía del 16/11/2026 (ventanas A 13:30–15:00 y B 14:30–16:00). La red es modelada: 1 subestación, 2 alimentadores, 16 postes y 32 clientes. Esperado en AFECTADOS: 12, 20, 8 y 0."),
    dict(id="ejemplo", nombre="Red de ejemplo de la v1 (16 nodos, 2 subestaciones)", **esc(d),
         descripcion="Los mismos datos/nodos.csv, tramos.csv y eventos.csv de la v1 en Java. Incluye un anillo rechazado, un tramo repetido y un nodo que no existe (C9)."),
    dict(id="respaldo", nombre="Respaldo entre 3 subestaciones", **esc(os.path.join(esc_v2, "respaldo")),
         descripcion="Una falla deja sin luz a C12–C14; se cierra el tramo de respaldo P14–P23 y pasan a la zona de S2. Luego se ve por qué otros cierres se rechazan (anillo)."),
    dict(id="ciudad", nombre="Ciudad generada (393 nodos, 4 subestaciones)", **esc(os.path.join(esc_v2, "ciudad")),
         descripcion="Red grande generada con semilla fija para ver la escala: 4 cortes programados (22, 34, 46 y 65 clientes sin luz) y su reposición."),
]
datos = json.dumps({"java": java, "escenarios": escenarios}, ensure_ascii=False).replace("</", "<\\/")
html = leer(os.path.join(aqui, "plantilla.html"))
html = html.replace("/*__MOTOR__*/", leer(os.path.join(aqui, "motor.js"))).replace("/*__DATOS__*/", datos).replace("/*__APP__*/", leer(os.path.join(aqui, "app.js")))
open(salida, "w", encoding="utf-8", newline="\n").write(html)
print(salida, len(html) // 1024, "KB")
