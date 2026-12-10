# Genera los escenarios nuevos de RedLuz v2 (CSV que también lee la v1 en Java).
import random, os, sys
out = sys.argv[1]

def escribir(carpeta, nodos, tramos, eventos):
    os.makedirs(carpeta, exist_ok=True)
    with open(os.path.join(carpeta, "nodos.csv"), "w", newline="\n") as f:
        f.write("id,tipo,latitud,longitud\n")
        for i, t, la, lo in nodos:
            f.write(f"{i},{t},{la:.7f},{lo:.7f}\n")
    with open(os.path.join(carpeta, "tramos.csv"), "w", newline="\n") as f:
        f.write("origen,destino,km\n")
        for a, b in tramos:
            f.write(f"{a},{b},\n")
    with open(os.path.join(carpeta, "eventos.csv"), "w", newline="\n") as f:
        f.write("evento,a,b,km,nota\n")
        for e in eventos:
            f.write(",".join(e) + "\n")

# ---------- Escenario respaldo: 3 subestaciones y tramos de respaldo ----------
LAT0, LON0, D = -12.0700, -77.0450, 0.0015
def pos(x, y): return (LAT0 + y * D, LON0 + x * D)
N, T = [], []
def nodo(i, t, x, y):
    la, lo = pos(x, y); N.append((i, t, la, lo))
nodo("S1", "SUBESTACION", 0, 0)
nodo("S2", "SUBESTACION", 12, 0)
nodo("S3", "SUBESTACION", 6, 7)
# alimentador 1 (S1 hacia la derecha), 2 (S2 hacia la izquierda), 3 (S3 hacia abajo)
for k in range(1, 5):
    nodo(f"P1{k}", "POSTE", 1.4 * k, 0); nodo(f"C1{k}", "CLIENTE", 1.4 * k, -1.2)
    T.append(("S1" if k == 1 else f"P1{k-1}", f"P1{k}")); T.append((f"P1{k}", f"C1{k}"))
for k in range(1, 4):
    nodo(f"P2{k}", "POSTE", 12 - 1.4 * k, 0); nodo(f"C2{k}", "CLIENTE", 12 - 1.4 * k, -1.2)
    T.append(("S2" if k == 1 else f"P2{k-1}", f"P2{k}")); T.append((f"P2{k}", f"C2{k}"))
for k in range(1, 4):
    nodo(f"P3{k}", "POSTE", 6, 7 - 1.6 * k); nodo(f"C3{k}", "CLIENTE", 7.2, 7 - 1.6 * k)
    T.append(("S3" if k == 1 else f"P3{k-1}", f"P3{k}")); T.append((f"P3{k}", f"C3{k}"))
E = [
    ("AFECTADOS", "", "", "", "Estado inicial: todo con luz"),
    ("CORTAR", "P11", "P12", "", "Falla en el alimentador 1"),
    ("AFECTADOS", "", "", "", "Quedan sin luz C12 C13 C14"),
    ("CONECTAR", "P14", "P23", "", "Respaldo: se cierra el tramo P14-P23 hacia S2"),
    ("RUTA", "C13", "", "", "Ahora C13 se alimenta desde S2"),
    ("AFECTADOS", "", "", "", "Todos recuperan la luz"),
    ("CONECTAR", "P13", "P33", "", "Segundo respaldo hacia S3: cerraría un anillo"),
    ("CONECTAR", "P11", "P12", "", "Reparar sin abrir el respaldo: también cerraría un anillo"),
    ("CORTAR", "P14", "P23", "", "Se abre el respaldo"),
    ("CONECTAR", "P11", "P12", "", "Se repara la falla"),
    ("ZONA", "C11", "C13", "", "C11 y C13 vuelven a la zona de S1"),
    ("ZONA", "C13", "C21", "", "C21 sigue en la zona de S2"),
]
# km en blanco: la v1 los calcula con haversine; para CONECTAR hay que dar km
import math
def hav(a, b):
    R = 6371.0
    la1, lo1, la2, lo2 = map(math.radians, (a[0], a[1], b[0], b[1]))
    h = math.sin((la2-la1)/2)**2 + math.cos(la1)*math.cos(la2)*math.sin((lo2-lo1)/2)**2
    return 2 * R * math.asin(math.sqrt(h))
coord = {i: (la, lo) for i, _, la, lo in N}
def km(a, b): return f"{round(hav(coord[a], coord[b]) * 1000) / 1000:g}"
E = [(e, a, b, km(a, b) if e == "CONECTAR" else k, n) for e, a, b, k, n in E]
escribir(os.path.join(out, "respaldo"), N, T, E)

# ---------- Escenario ciudad: red grande generada (semilla fija) ----------
rnd = random.Random(2026)
N2, T2 = [], []
LAT1, LON1, D2 = -12.0500, -77.0300, 0.0009
W, H = 18, 14
subs = {(2, 2): "S_N", (15, 2): "S_E", (2, 11): "S_O", (15, 11): "S_S"}
coord2 = {}
def add(i, t, x, y):
    la, lo = LAT1 + y * D2, LON1 + x * D2
    N2.append((i, t, la, lo)); coord2[i] = (la, lo)
for (x, y), s in subs.items():
    add(s, "SUBESTACION", x, y)
def pid(x, y): return subs.get((x, y)) or f"P{x:02d}{y:02d}"
for y in range(H):
    for x in range(W):
        if (x, y) not in subs:
            add(pid(x, y), "POSTE", x, y)
# crecimiento aleatorio simultáneo desde las 4 subestaciones (bosque abarcador)
visit = set(subs); frontera = []
for (x, y) in subs:
    for dx, dy in ((1,0),(-1,0),(0,1),(0,-1)):
        frontera.append(((x, y), (x+dx, y+dy)))
while frontera:
    i = rnd.randrange(len(frontera)); frontera[i], frontera[-1] = frontera[-1], frontera[i]
    a, b = frontera.pop()
    if not (0 <= b[0] < W and 0 <= b[1] < H) or b in visit: continue
    visit.add(b); T2.append((pid(*a), pid(*b)))
    for dx, dy in ((1,0),(-1,0),(0,1),(0,-1)):
        frontera.append((b, (b[0]+dx, b[1]+dy)))
clientes = []
for y in range(H):
    for x in range(W):
        if (x, y) in subs or rnd.random() > 0.55: continue
        c = f"C{x:02d}{y:02d}"; add(c, "CLIENTE", x + 0.35, y + 0.3)
        T2.append((pid(x, y), c)); clientes.append(c)
coord = coord2
postes = [t for t in T2 if t[0][0] in "PS" and t[1][0] == "P"]
E2 = [("AFECTADOS", "", "", "", "Estado inicial")]
# clientes aguas abajo de cada tramo (para elegir cortes que se noten)
hijos = {}
for a, b in T2: hijos.setdefault(a, []).append(b)
def abajo(n): return (1 if n.startswith("C") else 0) + sum(abajo(h) for h in hijos.get(n, []))
buenos = [t for t in postes if 12 <= abajo(t[1]) <= 35]
cortes = rnd.sample(buenos, 4)
for k, (a, b) in enumerate(cortes, 1):
    E2.append(("CORTAR", a, b, "", f"Corte programado {k}"))
    E2.append(("AFECTADOS", "", "", "", ""))
c = rnd.choice(clientes); E2.append(("LUZ", c, "", "", "")); E2.append(("RUTA", c, "", "", ""))
for k, (a, b) in enumerate(cortes, 1):
    E2.append(("CONECTAR", a, b, km(a, b), f"Reposición {k}"))
E2.append(("AFECTADOS", "", "", "", "Todo repuesto"))
E2.append(("RUTA", c, "", "", ""))
E2.append(("ZONA", clientes[0], clientes[-1], "", ""))
escribir(os.path.join(out, "ciudad"), N2, T2, E2)
print(len(N), len(T), len(N2), len(T2), len(clientes))
