// =====================================================================
// MOTOR de RedLuz v2: la MISMA lógica que la v1 en Java
//   motor/Nodo.java, motor/LinkCutTree.java y modelo/RedElectrica.java
// Cada método lleva el mismo nombre que en Java. La única diferencia es
// que aquí se anotan "pasos" (Traza) para resaltar el código y el mapa.
// =====================================================================

// ---------- Traza: pasos del motor para el panel "Motor por dentro" ----------
const Traza = {
  activa: true,
  pasos: [],
  max: 4000,
  recortada: false,
  limpiar() { this.pasos = []; this.recortada = false; },
  // archivo y metodo ubican la línea del código Java; trozo es el texto de esa línea
  paso(archivo, metodo, trozo, mensaje, foco) {
    if (!this.activa) return;
    if (this.pasos.length >= this.max) { this.recortada = true; return; }
    const nodos = (foco || []).filter(Boolean);
    this.pasos.push({
      archivo, metodo, trozo, mensaje,
      foco: nodos.map(n => n.ref).filter(Boolean),
      splay: nodos.length ? fotoSplay(nodos[0], nodos) : null,
    });
  },
};

// Foto del árbol splay que contiene a x (para dibujarlo). No cambia nada.
function fotoSplay(x, destacados) {
  let raiz = x;
  while (!raiz.esRaizSplay()) raiz = raiz.padre;
  let cuenta = 0;
  const copiar = (n) => {
    if (!n || cuenta >= 90) return null;
    cuenta++;
    return {
      e: n.etiqueta, t: n.cuentaTramo ? 'tramo' : (n.etiqueta.startsWith('FUENTE') ? 'virtual' : 'vertice'),
      km: n.km, inv: n.invertido, d: destacados.includes(n) ? destacados.indexOf(n) + 1 : 0,
      izq: copiar(n.izq), der: copiar(n.der),
    };
  };
  return { arbol: copiar(raiz), pathParent: raiz.padre ? raiz.padre.etiqueta : null, recortado: cuenta >= 90 };
}

// ---------- Nodo.java ----------
class Nodo {
  constructor(etiqueta, km, cuentaTramo, marcaSubestacion, ref) {
    this.izq = null; this.der = null; this.padre = null;
    this.invertido = false;
    this.etiqueta = etiqueta;
    this.km = km;
    this.cuentaTramo = cuentaTramo;
    this.marcaSubestacion = marcaSubestacion;
    this.ref = ref || null;              // a qué dibujo del mapa corresponde (solo v2)
    this.actualizar();
  }
  actualizar() {
    this.sumaKm = this.km;
    this.sumaTramos = this.cuentaTramo;
    this.maxMarca = this.marcaSubestacion;
    if (this.izq) {
      this.sumaKm += this.izq.sumaKm; this.sumaTramos += this.izq.sumaTramos;
      this.maxMarca = Math.max(this.maxMarca, this.izq.maxMarca);
    }
    if (this.der) {
      this.sumaKm += this.der.sumaKm; this.sumaTramos += this.der.sumaTramos;
      this.maxMarca = Math.max(this.maxMarca, this.der.maxMarca);
    }
  }
  empujar() {
    if (this.invertido) {
      const temporal = this.izq; this.izq = this.der; this.der = temporal;
      if (this.izq) this.izq.invertido = !this.izq.invertido;
      if (this.der) this.der.invertido = !this.der.invertido;
      this.invertido = false;
    }
  }
  esRaizSplay() {
    return this.padre === null || (this.padre.izq !== this && this.padre.der !== this);
  }
}

// ---------- LinkCutTree.java ----------
const LCT = 'LinkCutTree';
class LinkCutTree {
  rotar(x) {
    const p = x.padre, g = p.padre, pEraRaiz = p.esRaizSplay();
    if (p.izq === x) {
      p.izq = x.der; if (x.der) x.der.padre = p; x.der = p;
    } else {
      p.der = x.izq; if (x.izq) x.izq.padre = p; x.izq = p;
    }
    p.padre = x; x.padre = g;
    if (!pEraRaiz) { if (g.izq === p) g.izq = x; else g.der = x; }
    p.actualizar(); x.actualizar();
  }

  splay(x) {
    const pila = [x];
    let actual = x;
    while (!actual.esRaizSplay()) { actual = actual.padre; pila.push(actual); }
    let habiaInversion = false;
    while (pila.length) { const n = pila.pop(); if (n.invertido) habiaInversion = true; n.empujar(); }
    if (habiaInversion) Traza.paso(LCT, 'splay', 'pila.pop().empujar();', `splay(${x.etiqueta}): se aplican inversiones pendientes`, [x]);
    if (!x.esRaizSplay()) Traza.paso(LCT, 'splay', 'while (!x.esRaizSplay())', `splay(${x.etiqueta}): subir ${x.etiqueta} a la raíz de su splay`, [x, x.padre]);
    while (!x.esRaizSplay()) {
      const p = x.padre;
      if (!p.esRaizSplay()) {
        const g = p.padre;
        const zigZig = (g.izq === p) === (p.izq === x);
        this.rotar(zigZig ? p : x);
        Traza.paso(LCT, 'splay', 'rotar(zigZig ? p : x);',
          zigZig ? `zig-zig: rotar ${p.etiqueta} sobre ${g.etiqueta}` : `zig-zag: rotar ${x.etiqueta} sobre ${p.etiqueta}`, [x, p, g]);
      }
      const q = x.padre;
      this.rotar(x);
      Traza.paso(LCT, 'splay', 'rotar(x);', `rotar ${x.etiqueta} sobre ${q.etiqueta}`, [x, q]);
    }
  }

  access(x) {
    Traza.paso(LCT, 'access', 'Nodo y = null;', `access(${x.etiqueta}): armar el camino raíz → ${x.etiqueta}`, [x]);
    let y = null;
    for (let z = x; z !== null; z = z.padre) {
      this.splay(z);
      z.der = y;
      z.actualizar();
      Traza.paso(LCT, 'access', 'z.der = y;',
        y ? `${z.etiqueta}.der = ${y.etiqueta}: se pega el camino que viene de abajo` : `${z.etiqueta}.der = null: se suelta lo que colgaba abajo`, [z, y]);
      y = z;
    }
    this.splay(x);
    Traza.paso(LCT, 'access', 'splay(x);', `${x.etiqueta} queda en la raíz con el camino completo`, [x]);
  }

  makeRoot(x) {
    this.access(x);
    x.invertido = !x.invertido;
    Traza.paso(LCT, 'makeRoot', 'x.invertido = !x.invertido;', `makeRoot(${x.etiqueta}): se invierte el camino (marca perezosa)`, [x]);
  }

  findRoot(x) {
    this.access(x);
    let actual = x;
    actual.empujar();
    while (actual.izq !== null) { actual = actual.izq; actual.empujar(); }
    this.splay(actual);
    Traza.paso(LCT, 'findRoot', 'return actual;', `findRoot(${x.etiqueta}) = ${actual.etiqueta} (el más a la izquierda)`, [actual, x]);
    return actual;
  }

  connected(x, y) {
    const r = x === y || this.findRoot(x) === this.findRoot(y);
    Traza.paso(LCT, 'connected', 'return x == y', `connected(${x.etiqueta}, ${y.etiqueta}) = ${r}`, [x, y]);
    return r;
  }

  link(x, y) {
    this.makeRoot(x);
    if (this.findRoot(y) === x) {
      Traza.paso(LCT, 'link', 'return false;', `link rechazado: ${y.etiqueta} ya está en el árbol de ${x.etiqueta}`, [x, y]);
      return false;
    }
    x.padre = y;
    Traza.paso(LCT, 'link', 'x.padre = y;', `link: ${x.etiqueta} cuelga de ${y.etiqueta} (path-parent)`, [x, y]);
    return true;
  }

  cut(x, y) {
    this.makeRoot(x);
    this.access(y);
    x.empujar();
    if (y.izq !== x || x.der !== null) {
      Traza.paso(LCT, 'cut', 'return false;', `cut: ${x.etiqueta} y ${y.etiqueta} no son vecinos`, [x, y]);
      return false;
    }
    y.izq = null; x.padre = null; y.actualizar();
    Traza.paso(LCT, 'cut', 'y.izq = null;', `cut: se separan ${x.etiqueta} y ${y.etiqueta}`, [y, x]);
    return true;
  }

  camino(x, y) {
    this.makeRoot(x);
    this.access(y);
    Traza.paso(LCT, 'camino', 'return y;', `el splay de ${y.etiqueta} es el camino ${x.etiqueta} → ${y.etiqueta}`, [y, x]);
    return y;
  }
}

// ---------- RedElectrica.java ----------
const RED = 'RedElectrica';
const Resultado = { OK: 'OK', ANILLO: 'ANILLO', YA_EXISTE: 'YA_EXISTE', NO_EXISTE: 'NO_EXISTE', NODO_DESCONOCIDO: 'NODO_DESCONOCIDO', DATO_INVALIDO: 'DATO_INVALIDO' };
const TIPOS = ['SUBESTACION', 'POSTE', 'CLIENTE'];

function claveTramo(a, b) { return a < b ? a + '|' + b : b + '|' + a; }

class RedElectrica {
  constructor() {
    this.lct = new LinkCutTree();
    this.fuente = new Nodo('FUENTE', 0, 0, -1, { tipo: 'fuente' });
    this.nodos = new Map();
    this.subestaciones = [];
    this.clientes = [];
    this.nodosTramo = new Map();
    this.datosTramo = new Map();
  }

  agregarNodo(id, tipo) {
    if (!id || id.includes('|') || !TIPOS.includes(tipo)) return Resultado.DATO_INVALIDO;
    if (this.nodos.has(id)) return Resultado.YA_EXISTE;
    const esSubestacion = tipo === 'SUBESTACION';
    const marca = esSubestacion ? this.subestaciones.length : -1;
    const nodo = new Nodo(id, 0, 0, marca, { tipo: 'nodo', id });
    this.nodos.set(id, nodo);
    if (tipo === 'CLIENTE') this.clientes.push(id);
    if (esSubestacion) {
      this.subestaciones.push(id);
      const enlace = new Nodo('FUENTE-' + id, 0, 0, -1, { tipo: 'nodo', id });
      this.lct.link(enlace, this.fuente);
      this.lct.link(nodo, enlace);
    }
    return Resultado.OK;
  }

  conectar(a, b, km) {
    const na = this.nodos.get(a), nb = this.nodos.get(b);
    if (!na || !nb) return Resultado.NODO_DESCONOCIDO;
    if (a === b || !(km > 0)) return Resultado.DATO_INVALIDO;
    const clave = claveTramo(a, b);
    if (this.nodosTramo.has(clave)) return Resultado.YA_EXISTE;
    Traza.paso(RED, 'conectar', 'if (lct.connected(na, nb))', `¿${a} y ${b} ya están conectados? (si sí, se cerraría un anillo)`, [na, nb]);
    if (this.lct.connected(na, nb)) {
      Traza.paso(RED, 'conectar', 'return Resultado.ANILLO;', 'RECHAZADO: cerraría un anillo', [na, nb]);
      return Resultado.ANILLO;
    }
    const tramo = new Nodo(a + '-' + b, km, 1, -1, { tipo: 'tramo', clave });
    Traza.paso(RED, 'conectar', 'lct.link(na, tramo);', `link(${a}, tramo) y link(tramo, ${b}): el tramo es un nodo con ${km} km`, [na, nb]);
    this.lct.link(na, tramo);
    this.lct.link(tramo, nb);
    this.nodosTramo.set(clave, tramo);
    this.datosTramo.set(clave, [a, b, km]);
    return Resultado.OK;
  }

  cortar(a, b) {
    const na = this.nodos.get(a), nb = this.nodos.get(b);
    if (!na || !nb) return Resultado.NODO_DESCONOCIDO;
    const clave = claveTramo(a, b);
    const tramo = this.nodosTramo.get(clave);
    if (!tramo) return Resultado.NO_EXISTE;
    this.nodosTramo.delete(clave);
    this.datosTramo.delete(clave);
    Traza.paso(RED, 'cortar', 'lct.cut(na, tramo);', `cut(${a}, tramo) y cut(tramo, ${b})`, [tramo, na, nb]);
    this.lct.cut(na, tramo);
    this.lct.cut(tramo, nb);
    return Resultado.OK;
  }

  tieneLuz(id) {
    const nodo = this.nodos.get(id);
    if (nodo) Traza.paso(RED, 'tieneLuz', 'return nodo != null && lct.connected(nodo, fuente);', `¿${id} está conectado a FUENTE?`, [nodo]);
    return !!nodo && this.lct.connected(nodo, this.fuente);
  }

  mismaZona(a, b) {
    const na = this.nodos.get(a), nb = this.nodos.get(b);
    if (!na || !nb) return false;
    if (this.tieneLuz(a) && this.tieneLuz(b)) {
      Traza.paso(RED, 'mismaZona', 'return ruta(a).subestacion', 'los dos tienen luz: se comparan sus subestaciones', [na, nb]);
      return this.ruta(a).subestacion === this.ruta(b).subestacion;
    }
    Traza.paso(RED, 'mismaZona', 'return lct.connected(na, nb);', 'alguno está sin luz: basta con connected', [na, nb]);
    return this.lct.connected(na, nb);
  }

  ruta(id) {
    if (!this.tieneLuz(id)) return null;
    Traza.paso(RED, 'ruta', 'Nodo camino = lct.camino(fuente, nodos.get(id));', `makeRoot(FUENTE) + access(${id})`, [this.nodos.get(id)]);
    const camino = this.lct.camino(this.fuente, this.nodos.get(id));
    const subestacion = this.subestaciones[camino.maxMarca];
    Traza.paso(RED, 'ruta', 'return new Ruta(', `agregados de la raíz: ${camino.sumaKm.toFixed(3)} km, ${camino.sumaTramos} tramos, subestación ${subestacion}`, [camino]);
    return { subestacion, km: camino.sumaKm, tramos: camino.sumaTramos };
  }

  clientesSinLuz() {
    const sinLuz = this.clientes.filter(id => !this.tieneLuz(id));
    return sinLuz.sort();
  }

  existeNodo(id) { return this.nodos.has(id); }
  numeroNodos() { return this.nodos.size; }
  tramos() { return [...this.datosTramo.values()]; }
}

// ---------- Mensajes.java + ProcesadorEventos.java ----------
function mensajeDe(r) {
  switch (r) {
    case 'OK': return 'OK';
    case 'ANILLO': return 'RECHAZADO: cerraría un anillo (ya están conectados o ambas zonas tienen subestación)';
    case 'YA_EXISTE': return 'ya existe';
    case 'NO_EXISTE': return 'ese tramo no existe';
    case 'NODO_DESCONOCIDO': return 'nodo desconocido';
    case 'DATO_INVALIDO': return 'dato inválido';
    default: return r;
  }
}
function textoResultado(r) {
  if (r === 'OK') return 'OK';
  const m = mensajeDe(r);
  return m.startsWith('RECHAZADO') ? m : 'ERROR: ' + m;
}
function numeroCsv(t) {
  if (t === undefined || t === null || String(t).trim() === '') return null;
  const v = Number(String(t).trim());
  return Number.isFinite(v) ? v : null;
}
function ejecutarEvento(red, evento, a, b, km) {
  switch (evento) {
    case 'CONECTAR': {
      const v = numeroCsv(km);
      if (v === null) return 'ERROR: km inválido';
      return textoResultado(red.conectar(a, b, v));
    }
    case 'CORTAR': return textoResultado(red.cortar(a, b));
    case 'LUZ':
      if (!red.existeNodo(a)) return 'ERROR: nodo desconocido';
      return red.tieneLuz(a) ? 'CON LUZ' : 'SIN LUZ';
    case 'RUTA': {
      if (!red.existeNodo(a)) return 'ERROR: nodo desconocido';
      const r = red.ruta(a);
      return r === null ? 'SIN LUZ' : `desde ${r.subestacion}: ${r.km.toFixed(2)} km, ${r.tramos} tramos`;
    }
    case 'AFECTADOS': {
      const s = red.clientesSinLuz();
      if (!s.length) return '0 clientes sin luz';
      const m = Math.min(5, s.length);
      return s.length + ' clientes sin luz: ' + s.slice(0, m).join(', ') + (s.length > m ? ', …' : '');
    }
    case 'ZONA': return red.mismaZona(a, b) ? 'MISMA ZONA' : 'ZONAS DISTINTAS';
    default: return `ERROR: evento desconocido '${evento}'`;
  }
}

// ---------- LectorCsv.java + Geo.java ----------
function haversineKm(lat1, lon1, lat2, lon2) {
  const rad = Math.PI / 180, dLat = (lat2 - lat1) * rad, dLon = (lon2 - lon1) * rad;
  const a = Math.sin(dLat / 2) ** 2 + Math.cos(lat1 * rad) * Math.cos(lat2 * rad) * Math.sin(dLon / 2) ** 2;
  return 2 * 6371.0 * Math.asin(Math.sqrt(a));
}
// Filas de datos: [numeroDeLinea, col1, col2, ...] sin encabezado ni líneas vacías
function leerFilas(texto) {
  const filas = [];
  texto.replace(/^\uFEFF/, '').split(/\r?\n/).forEach((linea, i) => {
    linea = linea.trim();
    if (i === 0 || linea === '') return;
    filas.push([String(i + 1), ...linea.split(/\s*[,;]\s*/)]);
  });
  return filas;
}
function cargarNodos(texto, red, errores, coordenadas, info) {
  let n = 0;
  for (const f of leerFilas(texto)) {
    if (f.length < 3) { errores.push(`Línea ${f[0]}: se esperaba id,tipo`); continue; }
    const id = f[1], tipo = f[2].toUpperCase();
    const r = red.agregarNodo(id, tipo);
    if (r !== 'OK') { errores.push(`Línea ${f[0]} (${id}): ${mensajeDe(r)}`); continue; }
    let lat = null, lon = null;
    if (f.length >= 5 && f[3] !== '') {
      lat = numeroCsv(f[3]); lon = numeroCsv(f[4]);
      if (lat === null || lon === null || Math.abs(lat) > 90 || Math.abs(lon) > 180) {
        errores.push(`Línea ${f[0]} (${id}): coordenadas inválidas, se ignoran`); lat = lon = null;
      } else coordenadas.set(id, [lat, lon]);
    }
    info.set(id, { id, tipo, lat, lon });
    n++;
  }
  return n;
}
function cargarTramos(texto, red, errores, coordenadas, conocidos) {
  let n = 0;
  for (const f of leerFilas(texto)) {
    if (f.length < 3) { errores.push(`Línea ${f[0]}: se esperaba origen,destino,km`); continue; }
    let km = numeroCsv(f[3]);
    const ca = coordenadas.get(f[1]), cb = coordenadas.get(f[2]);
    if ((f[3] || '') === '' && ca && cb) km = Math.max(Math.round(haversineKm(ca[0], ca[1], cb[0], cb[1]) * 1000), 1) / 1000;
    if (km === null) { errores.push(`Línea ${f[0]}: km '${f[3] || ''}' no es un número (o faltan coordenadas)`); continue; }
    const r = red.conectar(f[1], f[2], km);
    if (r !== 'OK') { errores.push(`Línea ${f[0]} (${f[1]}-${f[2]}): ${mensajeDe(r)}`); continue; }
    if (conocidos) conocidos.set(claveTramo(f[1], f[2]), { a: f[1], b: f[2], km });
    n++;
  }
  return n;
}

if (typeof module !== 'undefined') {
  module.exports = { Traza, Nodo, LinkCutTree, RedElectrica, ejecutarEvento, leerFilas, cargarNodos, cargarTramos, claveTramo, haversineKm };
}
