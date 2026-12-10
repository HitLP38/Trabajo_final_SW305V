# RedLuz FX · Red eléctrica dinámica con Link-Cut Trees

Proyecto final de Algoritmia Avanzada (SW305), Grupo 5, tema 5.b. UNI, 2026-2.

RedLuz FX es una aplicación de escritorio en Java (JavaFX) que simula una red eléctrica de distribución. En el mapa se cortan y conectan tramos, se consulta si un cliente tiene luz, su ruta de alimentación en km y si dos nodos están en la misma zona. Todo se resuelve con un **Link-Cut Tree** (árboles splay). El reproductor muestra, paso a paso, cómo cambia el árbol splay y qué línea del código Java se ejecuta.

Integrantes:

- Cerron Arica, Gianpierre Eyner (20254049F)
- Guzman Lopez, Raul Antonio (20255009H)
- Loli Aldunate, Cesar Antoni (20250172H)

Docente: Ing. Jorge Medianero Acosta.

## Estructura

```
06_codigo/src/redluz/   motor y modelo en Java (Nodo, LinkCutTree, RedElectrica, LectorCsv…)
11_app_fx/
  src/redluz/app/       interfaz JavaFX (ui), servicio, traza paso a paso y recursos
  icono/RedLuz.ico      icono del ejecutable
  construir.ps1         compila y arma RedLuz.exe con jpackage
```

La app compila el motor directamente desde `06_codigo/src`: no hay copia del algoritmo.

## Instalación

### Opción 1. Usar el ejecutable (sin instalar Java)

1. En la página del repositorio, entrar a **Releases** y descargar **RedLuz-v3-windows.zip**.
2. Extraer el ZIP completo.
3. Abrir la carpeta **RedLuz** y ejecutar **RedLuz.exe** con doble clic.

El ZIP trae su propio runtime de Java. Conservar juntos `RedLuz.exe`, la carpeta `app` y la carpeta `runtime`.

### Opción 2. Compilar desde el código (Windows)

Requisitos: **Liberica JDK 21 Full** (incluye JavaFX y jpackage), descargable de https://bell-sw.com/pages/downloads/ .

1. `git clone https://github.com/HitLP38/Trabajo_final_SW305V.git`
2. `cd Trabajo_final_SW305V`
3. `$env:JAVA_HOME = "C:\Program Files\BellSoft\LibericaJDK-21-Full"` (ajustar a la ruta donde se instaló)
4. `powershell -NoProfile -ExecutionPolicy Bypass -File 11_app_fx\construir.ps1 -Zip`
5. Abrir `11_app_fx\dist\RedLuz\RedLuz.exe`

El paso 4 compila con `javac`, arma `RedLuz.jar` y crea `RedLuz.exe` con `jpackage`. Con `-Zip` deja también `11_app_fx\dist\RedLuz-v3-windows.zip`.

## Uso

1. La app abre el escenario **Magdalena del Mar** (cortes programados reales de Pluz Energía, 16/11/2026, con una red modelada).
2. Pulsar **Siguiente evento** para reproducir cada corte o reposición. Los AFECTADOS deben salir 12, 20, 8 y 0.
3. Para consultar un nodo: **Operación → ¿Tiene luz?**. La ventana muestra la respuesta, el algoritmo, la complejidad, el tiempo y los pasos.
4. **Cortar tramo** muestra una vista previa de los clientes que se quedarían sin luz antes de confirmar.
5. En el reproductor se puede pausar, elegir un paso y cambiar la velocidad. El árbol splay, el código Java y el mapa siguen el paso elegido.
6. **Nuevo** permite insertar subestaciones, postes y casas, conectarlos arrastrando y guardar el circuito.
7. **Abrir escenario CSV**: elegir un `nodos.csv`; se cargan también `tramos.csv` y `eventos.csv` de la misma carpeta.
8. **Vista**: distribución de la expo y tema claro u oscuro.

Escenarios incluidos: Magdalena del Mar, red de ejemplo (16 nodos), respaldo entre 3 subestaciones y ciudad generada (393 nodos).

Formato de los CSV: `nodos.csv` (`id,tipo[,latitud,longitud]`), `tramos.csv` (`origen,destino,km`) y `eventos.csv` (`evento,a,b,km[,nota]`).
