# Manual de pruebas · RedLuz v2

Este manual dice, paso a paso, **qué hacer en la app y qué resultado debe salir**. El motor es un Link-Cut Tree; la app muestra en el panel "Motor por dentro" el código Java que lo implementa.

## Los escenarios (CSV) disponibles

| Escenario | nodos | tramos | Carpeta de los CSV |
|---|---|---|---|
| Magdalena del Mar, cortes programados (caso real) | 49 | 48 | `06_codigo/datos/caso_real/` |
| Red de ejemplo | 16 | 13 | `06_codigo/datos/` |
| Respaldo entre 3 subestaciones | 23 | 20 | `escenarios/respaldo/` |
| Ciudad generada | 393 | 389 | `escenarios/ciudad/` |

Cada carpeta tiene `nodos.csv` (`id,tipo[,latitud,longitud]`), `tramos.csv` (`origen,destino,km`; si km está vacío se calcula con haversine) y `eventos.csv` (`evento,a,b,km[,nota]`).

---

### B0. Abrir la app

Doble clic en `RedLuz_App_v2.html` (se abre en Edge o Chrome). No necesita internet ni instalar nada.

La pantalla tiene tres zonas:

- **Mapa de la red** (centro): subestaciones ⚡, postes y clientes (verde con luz, rojo con ✕ sin luz). Cada zona toma el color de su subestación. Los tramos punteados están abiertos.
- **Menú ☰** (derecha): las operaciones, numeradas por bloques (1 a 9).
- **Motor por dentro** (abajo): el código Java que se está ejecutando con la línea resaltada, el árbol splay del paso y la lista de pasos.

Controles: arrastrar mueve el mapa, la rueda hace zoom, `0` ajusta, `E` ejecuta el siguiente evento, `espacio` reproduce los pasos del motor y `←` `→` avanzan de uno en uno. Los botones – y ⤢ de cada panel lo colapsan o lo maximizan (`Esc` restaura).

### B1. Caso real de Magdalena del Mar (la demo de la expo)

1. En **Escenario** elegir `Magdalena del Mar · cortes programados (caso real)` (es el que abre por defecto).
2. En el menú, bloque **9 Eventos del escenario**, pulsar **Siguiente evento** (o la tecla `E`) una vez por evento.
3. Verificar:

| Evento | Qué pasa en el mapa | Resultado esperado |
|---|---|---|
| 1 CORTAR P_A02 – P_A03 | la rama A se pone gris y sus clientes en rojo | `OK` |
| 2 AFECTADOS | | `12 clientes sin luz` |
| 5 CORTAR P_B04 – P_B05 | también se apaga parte de la rama B | `OK` |
| 6 AFECTADOS | | `20 clientes sin luz` |
| 9 CONECTAR P_A02 – P_A03 | la rama A vuelve a su color | `OK` |
| 10 AFECTADOS | | `8 clientes sin luz` |
| 13 CONECTAR P_B04 – P_B05 | todo con luz | `OK` |
| 14 AFECTADOS | | `0 clientes sin luz` |
| 16 RUTA C_B06_1 | la ruta queda en blanco | `desde S_SIM: 0.54 km, 7 tramos` |

Mientras corre cada evento, el panel de abajo anima los pasos: `access`, `splay`, rotaciones, `link` o `cut`, con la línea del Java resaltada.

### B2. Operar con clics (sin CSV de eventos)

Con cualquier escenario:

1. **Cortar:** clic en un tramo sólido → **✂ Cortar este tramo**. Esperado: `OK` y la parte de abajo se pone gris.
2. **Reconectar:** clic en el mismo tramo, ahora punteado → **⚡ Conectar este tramo**. Esperado: `OK`, o `RECHAZADO: cerraría un anillo` si esa parte ya recibió luz por otro lado.
3. **Luz y ruta:** clic en un cliente → **¿Tiene luz?** o **Ruta**. La ruta se dibuja en blanco con sus km.
4. **Misma zona:** clic en un nodo, luego en otro → **¿Misma zona que …?**

### B3. Respaldo entre 3 subestaciones

Elegir el escenario `Respaldo entre 3 subestaciones` y pulsar **Siguiente evento** 12 veces. Esperado: `23 nodos y 20 tramos`. AFECTADOS `0`, luego `3 clientes sin luz: C12, C13, C14`, el respaldo P14–P23 da `OK`, la ruta de C13 sale `desde S2: 1.47 km, 6 tramos`, los eventos 7 y 8 salen `RECHAZADO` y al final `MISMA ZONA` y `ZONAS DISTINTAS`. Es el mejor escenario para explicar por qué se rechaza un anillo.

### B4. Red de ejemplo, a mano

Elegir `Red de ejemplo de la v1 (16 nodos, 2 subestaciones)` y usar los bloques del menú:

| Bloque del menú | Qué poner | Esperado |
|---|---|---|
| 6–7 ¿Tiene luz? y ruta | Cliente `C1` → **Ruta de alimentación** | `desde S1: 1.40 km, 3 tramos` |
| 5 Cortar tramo | `P1` y `P2` → **Cortar** | `OK` |
| 4 Conectar tramo | `C3`, `C1`, km `0.3` → **Conectar** | `OK` |
| 4 Conectar tramo | `C4`, `C5`, km `0.9` → **Conectar** | `RECHAZADO: cerraría un anillo` |
| 8 ¿Misma zona? | `C1` y `C7` | `ZONAS DISTINTAS` |
| 2 Agregar nodo | Id `C99`, tipo `CLIENTE` → clic en el mapa donde va | queda ubicado |
| 4 Conectar tramo | `C99`, `P6`, km `0.4` | `OK` |
| 6–7 | Cliente `C99` → **Ruta** | `desde S2: 2.30 km, 3 tramos` |

Los campos también se llenan solos al hacer clic en los nodos del mapa.

### B5. Ciudad generada (escala)

Elegir `Ciudad generada (393 nodos, 4 subestaciones)`, pulsar **⏭ Todos** y revisar la tabla: los AFECTADOS deben ser 22, 34, 46, 65 y 0. Con tantos nodos conviene apagar **animar** en el panel del motor.

### B6. Cargar sus propios CSV

Bloque **1 Cargar mis CSV**: elegir `nodos.csv`, `tramos.csv` y (opcional) `eventos.csv` → **Cargar**. Aparece el escenario `Mis CSV`. Si los nodos no traen coordenadas, la red se dibuja como árbol.

---

## Qué demuestra cada prueba

| Requisito | Pruebas |
|---|---|
| Cargar datos por CSV y por teclado | B4 (agregar nodo), B6 |
| Conectar y cortar (link y cut) | B2, B4 |
| Consultar luz (connected) | B2 |
| Ruta con distancia (agregados del splay) | B1, B4 |
| Red radial: rechazo de anillos | B3, B4 |
| Lote de eventos con datos reales | B1 |
| Escala (cientos de nodos) | B5 |
| Ver el motor por dentro | panel "Motor por dentro" |
