# RedLuz v2 · Red eléctrica dinámica con Link-Cut Trees

Proyecto final de Algoritmia Avanzada (SW305), Grupo 5, tema 5.b. UNI, 2026-2.

RedLuz v2 es una app con mapa de una red eléctrica de distribución. Permite cortar y reconectar tramos, ver qué clientes se quedan sin luz, calcular la ruta de alimentación de un cliente (con sus km) y comprobar si dos nodos están en la misma zona. Todo se resuelve con un **Link-Cut Tree** (árboles splay), y el panel **Motor por dentro** muestra el código Java que se ejecuta, línea por línea, con el árbol splay de cada paso.

Integrantes:

- Cerron Arica, Gianpierre Eyner (20254049F)
- Guzman Lopez, Raul Antonio (20255009H)
- Loli Aldunate, Cesar Antoni (20250172H)

Docente: Ing. Jorge Medianero Acosta.

## Requisitos

- Un navegador: Microsoft Edge o Google Chrome (Windows, macOS o Linux).
- No necesita internet, ni instalar Java, ni servidor. La app es un solo archivo HTML.
- Solo para volver a generar el HTML: Python 3.

## Instalación

**Opción 1. Descargar el ZIP (sin git)**

1. En la página del repositorio, pulsar **Code → Download ZIP**.
2. Descomprimir el ZIP en cualquier carpeta.
3. Doble clic en `RedLuz_App_v2.html`.

**Opción 2. Clonar con git**

1. `git clone https://github.com/HitLP38/Trabajo_final_SW305V.git`
2. `cd Trabajo_final_SW305V`
3. Abrir `RedLuz_App_v2.html` con doble clic (o arrastrarlo al navegador).

## Uso

La pantalla tiene tres zonas:

- **Mapa de la red** (centro): subestaciones ⚡, postes y clientes (verde con luz, rojo con ✕ sin luz). Cada zona toma el color de su subestación. Los tramos punteados están abiertos.
- **Menú ☰** (derecha): las operaciones numeradas (cargar CSV, agregar nodo, conectar, cortar, ¿tiene luz?, ruta, misma zona, eventos).
- **Motor por dentro** (abajo): el código Java con la línea resaltada, el árbol splay y la lista de pasos (`access`, `splay`, rotaciones, `link`, `cut`).

Controles:

| Tecla o acción | Qué hace |
|---|---|
| Arrastrar / rueda | Mover el mapa / zoom |
| `0` | Ajustar el mapa a la pantalla |
| `E` | Ejecutar el siguiente evento del escenario |
| `espacio`, `←` `→` | Reproducir o avanzar los pasos del motor |
| Botones – y ⤢ de cada panel | Colapsar o maximizar (`Esc` restaura) |
| Clic en un tramo | Cortarlo o conectarlo |
| Clic en un cliente | ¿Tiene luz? y ruta de alimentación |

Prueba rápida: con el escenario **Magdalena del Mar** (abre por defecto), pulsar **Siguiente evento** varias veces. Los AFECTADOS deben salir 12, 20, 8 y 0.

Las pruebas completas, paso a paso y con el resultado esperado, están en [`MANUAL_DE_PRUEBAS.md`](MANUAL_DE_PRUEBAS.md).

## Escenarios incluidos

| Escenario | Nodos | Tramos | CSV |
|---|---|---|---|
| Magdalena del Mar, cortes programados (caso real) | 49 | 48 | `06_codigo/datos/caso_real/` |
| Red de ejemplo | 16 | 13 | `06_codigo/datos/` |
| Respaldo entre 3 subestaciones | 23 | 20 | `escenarios/respaldo/` |
| Ciudad generada | 393 | 389 | `escenarios/ciudad/` |

También se pueden cargar CSV propios desde el bloque **1 Cargar mis CSV**: `nodos.csv` (`id,tipo[,latitud,longitud]`), `tramos.csv` (`origen,destino,km`) y, opcional, `eventos.csv` (`evento,a,b,km[,nota]`).

## Estructura del repositorio

```
RedLuz_App_v2.html      la app (archivo único, offline)
MANUAL_DE_PRUEBAS.md    pruebas paso a paso
escenarios/             CSV de los escenarios respaldo y ciudad
fuente/                 código de la app
  motor.js              Link-Cut Tree, copia línea por línea del Java
  app.js                interfaz (mapa, menú, panel del motor)
  plantilla.html        esqueleto del HTML
  construir.py          arma RedLuz_App_v2.html
  gen_escenarios.py     genera los CSV de escenarios/
06_codigo/
  src/redluz/           código Java del motor (Nodo, LinkCutTree, RedElectrica…)
  datos/                CSV del ejemplo y del caso real
```

El motor de la app (`fuente/motor.js`) es una traducción línea por línea de `Nodo.java`, `LinkCutTree.java` y `RedElectrica.java`, y con los mismos CSV da los mismos resultados. El panel **Motor por dentro** muestra ese Java real.

## Volver a generar el HTML (solo si se cambia el código)

Desde la carpeta `fuente`:

1. `python gen_escenarios.py ../escenarios`
2. `python construir.py .. ../escenarios ../RedLuz_App_v2.html`

## Motor en Java (opcional)

La carpeta `06_codigo` tiene el código Java que la app muestra y copia (requiere Java 11 o superior). Para compilar y correr las pruebas, desde `06_codigo` en PowerShell:

1. `javac -encoding UTF-8 -d out (Get-ChildItem -Recurse -Filter *.java -Path src,pruebas,benchmark).FullName`
2. `java -cp out redluz.pruebas.Pruebas`
