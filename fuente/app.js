// =====================================================================
// INTERFAZ de RedLuz v2: mapa, menú y panel "Motor por dentro".
// Toda respuesta (luz, ruta, zona, afectados, conectar, cortar) la da el
// motor (RedElectrica + LinkCutTree). La interfaz solo dibuja.
// =====================================================================
const $ = (s) => document.querySelector(s);
const $$ = (s) => [...document.querySelectorAll(s)];
const COLORES_ZONA = ['#f6c945', '#4cc9f0', '#f472b6', '#80ed99', '#ff9f1c', '#b388ff', '#2dd4bf', '#fda4af'];

const E = {
  esc: null,            // escenario activo
  red: null,            // RedElectrica (motor)
  info: new Map(),      // id -> {id, tipo, lat, lon}
  pos: new Map(),       // id -> {x, y} en coordenadas del mundo
  conocidos: new Map(), // clave -> {a, b, km}: tramos activos y abiertos (para dibujar los abiertos)
  geo: null,            // proyección si el escenario tiene coordenadas
  eventos: [], evIdx: 0,
  sel: [],              // nodos elegidos con clic
  ruta: null,           // {claves:Set, nodos:Set}
  zona: new Map(),      // id -> índice de subestación (solo para pintar)
  pasos: [], paso: -1, titulo: '', reproduciendo: null,
  colocando: null,
  cam: { s: 1, tx: 0, ty: 0 },
  archivo: 'RedElectrica',
};

// ---------------------------------------------------------------------
// Escenarios
// ---------------------------------------------------------------------
function llenarEscenarios() {
  const sel = $('#selEscenario');
  sel.innerHTML = '';
  for (const esc of DATOS.escenarios) {
    const o = document.createElement('option');
    o.value = esc.id; o.textContent = esc.nombre;
    sel.appendChild(o);
  }
}

function cargarEscenario(esc) {
  E.esc = esc;
  E.red = new RedElectrica();
  E.info = new Map(); E.pos = new Map(); E.conocidos = new Map();
  E.sel = []; E.ruta = null; E.pasos = []; E.paso = -1; E.titulo = '';
  parar();
  const errores = [], coordenadas = new Map();
  Traza.activa = false;                       // la carga no se anima
  const nn = cargarNodos(esc.nodos, E.red, errores, coordenadas, E.info);
  const nt = cargarTramos(esc.tramos, E.red, errores, coordenadas, E.conocidos);
  Traza.activa = true;
  // tramos abiertos que trae el escenario (se dibujan punteados)
  for (const t of (esc.abiertos || [])) E.conocidos.set(claveTramo(t.a, t.b), t);
  E.eventos = leerFilas(esc.eventos || '').map(f => ({
    linea: f[0], evento: (f[1] || '').toUpperCase(), a: f[2] || '', b: f[3] || '', km: f[4] || '', nota: f[5] || '', res: null,
  }));
  // completar los tramos abiertos con los CONECTAR del archivo de eventos
  for (const ev of E.eventos) {
    if (ev.evento === 'CONECTAR' && E.red.existeNodo(ev.a) && E.red.existeNodo(ev.b) && numeroCsv(ev.km) !== null) {
      const k = claveTramo(ev.a, ev.b);
      if (!E.conocidos.has(k)) E.conocidos.set(k, { a: ev.a, b: ev.b, km: numeroCsv(ev.km) });
    }
  }
  E.evIdx = 0;
  ubicar();
  // distancia típica al vecino más cercano: decide el tamaño de los nodos en pantalla
  const pts = [...E.pos.values()];
  const cercanos = pts.map(p => Math.min(...pts.filter(q => q !== p).map(q => Math.hypot(p.x - q.x, p.y - q.y)))).filter(Number.isFinite).sort((p, q) => p - q);
  E.largoTipico = cercanos.length ? cercanos[Math.floor(cercanos.length / 2)] : 1;
  E.camManual = false;
  recalcularZonas();
  $('#nombreEsc').textContent = `· ${esc.nombre}`;
  $('#notaEsc').innerHTML = esc.descripcion || '';
  $('#bitacora').innerHTML = '';
  anotar('Cargar ' + esc.nombre, `Se cargaron ${nn} nodos y ${nt} tramos.` + (errores.length ? ` ${errores.length} filas descartadas.` : ''), 'info');
  errores.slice(0, 8).forEach(e => anotar('Descartada', e, 'mal'));
  $('#selEscenario').value = esc.id;
  llenarDatalist();
  pintarEventos();
  pintarPasos();
  ocultarTarjeta();
  $('#resultadoFlotante').style.display = 'none';
  ajustar();
}

function llenarDatalist() {
  const dl = $('#listaNodos');
  dl.innerHTML = '';
  [...E.info.keys()].sort().forEach(id => { const o = document.createElement('option'); o.value = id; dl.appendChild(o); });
}

// Posiciones: coordenadas reales (proyección local en km) o árbol automático
function ubicar() {
  const conCoord = [...E.info.values()].filter(n => n.lat !== null);
  if (conCoord.length && conCoord.length === E.info.size) {
    const lat0 = conCoord.reduce((s, n) => s + n.lat, 0) / conCoord.length;
    const lon0 = conCoord.reduce((s, n) => s + n.lon, 0) / conCoord.length;
    const kx = 111.320 * Math.cos(lat0 * Math.PI / 180), ky = 110.574;
    E.geo = {
      aMundo: (lat, lon) => ({ x: (lon - lon0) * kx, y: -(lat - lat0) * ky }),
      aGeo: (x, y) => ({ lat: lat0 - y / ky, lon: lon0 + x / kx }),
    };
    for (const n of E.info.values()) E.pos.set(n.id, E.geo.aMundo(n.lat, n.lon));
    return;
  }
  E.geo = null;
  // árbol: hojas en columnas consecutivas, padres al centro de sus hijos
  const ady = new Map([...E.info.keys()].map(id => [id, []]));
  for (const [a, b] of E.red.tramos()) { ady.get(a).push(b); ady.get(b).push(a); }
  const visto = new Set();
  let hoja = 0;
  const colocar = (id, prof) => {
    visto.add(id);
    const hijos = ady.get(id).filter(h => !visto.has(h)).sort();
    let x;
    if (!hijos.length) x = hoja++;
    else { const xs = hijos.map(h => { const p = colocar(h, prof + 1); return p.x; }); x = (Math.min(...xs) + Math.max(...xs)) / 2; }
    E.pos.set(id, { x: x * 1.0, y: prof * 1.35 });
    return { x };
  };
  const orden = [...E.info.values()].sort((p, q) => (p.tipo === 'SUBESTACION' ? 0 : 1) - (q.tipo === 'SUBESTACION' ? 0 : 1) || (p.id < q.id ? -1 : 1));
  for (const n of orden) if (!visto.has(n.id)) { colocar(n.id, n.tipo === 'SUBESTACION' ? 0 : 1); hoja += 0.6; }
}

// Solo para pintar: qué subestación alimenta a cada nodo (recorrido simple)
function recalcularZonas() {
  E.zona = new Map();
  const ady = new Map([...E.info.keys()].map(id => [id, []]));
  for (const [a, b] of E.red.tramos()) { ady.get(a).push(b); ady.get(b).push(a); }
  E.red.subestaciones.forEach((s, i) => {
    const cola = [s]; E.zona.set(s, i);
    while (cola.length) {
      const u = cola.shift();
      for (const v of ady.get(u)) if (!E.zona.has(v)) { E.zona.set(v, i); cola.push(v); }
    }
  });
  pintarStats();
}

// Camino subestación -> id sobre los tramos activos (para resaltar la ruta en el mapa)
function caminoEnMapa(id) {
  const ady = new Map([...E.info.keys()].map(n => [n, []]));
  for (const [a, b] of E.red.tramos()) { ady.get(a).push(b); ady.get(b).push(a); }
  const padre = new Map([[id, null]]); const cola = [id];
  let fin = null;
  while (cola.length) {
    const u = cola.shift();
    if (E.info.get(u).tipo === 'SUBESTACION') { fin = u; break; }
    for (const v of ady.get(u)) if (!padre.has(v)) { padre.set(v, u); cola.push(v); }
  }
  if (!fin) return null;
  const claves = new Set(), nodos = new Set([fin]);
  for (let u = fin; padre.get(u) !== null; u = padre.get(u)) { claves.add(claveTramo(u, padre.get(u))); nodos.add(padre.get(u)); }
  return { claves, nodos };
}

// ---------------------------------------------------------------------
// Operaciones: todas pasan por el motor y guardan sus pasos
// ---------------------------------------------------------------------
function operar(titulo, accion) {
  parar();
  Traza.limpiar();
  Traza.activa = $('#chkTraza').checked;
  const t0 = performance.now();
  const r = accion();
  const ms = performance.now() - t0;
  Traza.activa = true;
  E.pasos = Traza.pasos.slice();
  E.titulo = titulo + (Traza.recortada ? ` (se muestran los primeros ${Traza.max} pasos)` : '');
  E.ultimoMs = ms;
  recalcularZonas();
  pintarPasos();
  if (E.pasos.length && $('#chkAnimar').checked) { irAPaso(0); reproducir(); }
  else irAPaso(E.pasos.length - 1);
  return r;
}

function clase(texto) {
  if (/^(OK|CON LUZ|MISMA|desde|0 clientes)/.test(texto)) return 'ok';
  if (/^(ERROR|RECHAZADO|SIN LUZ)/.test(texto) || /sin luz:/.test(texto)) return 'mal';
  return 'info';
}

function mostrarResultado(op, texto) {
  const caja = $('#resultadoFlotante');
  caja.querySelector('.op').textContent = op;
  const r = caja.querySelector('.r');
  r.textContent = texto; r.className = 'r ' + clase(texto);
  caja.style.display = 'block';
  anotar(op, texto, clase(texto));
}

function anotar(op, texto, cls) {
  const li = document.createElement('li');
  li.innerHTML = `<div class="op"></div><div class="${cls}"></div>`;
  li.children[0].textContent = op; li.children[1].textContent = texto;
  $('#bitacora').prepend(li);
}

// Ejecuta un evento con el mismo texto de resultado que ProcesadorEventos.java
function ejecutar(evento, a, b, km, nota) {
  a = (a || '').trim(); b = (b || '').trim();
  const datos = b ? `${a} - ${b}${km !== '' && km !== undefined && km !== null ? ` (${km} km)` : ''}` : a;
  const titulo = `${evento} ${datos}`.trim();
  const res = operar(titulo, () => ejecutarEvento(E.red, evento, a, b, km === null || km === undefined ? '' : String(km)));
  if (evento === 'CONECTAR' && res === 'OK') E.conocidos.set(claveTramo(a, b), { a, b, km: numeroCsv(km) });
  E.ruta = null;
  if (evento === 'RUTA' && res.startsWith('desde')) { E.ruta = caminoEnMapa(a); E.ruta && E.ruta.nodos.add(a); }
  if (['LUZ', 'RUTA'].includes(evento) && E.red.existeNodo(a)) E.sel = [a];
  if (['CONECTAR', 'CORTAR', 'ZONA'].includes(evento) && E.red.existeNodo(a) && E.red.existeNodo(b)) E.sel = [a, b];
  mostrarResultado(titulo + (nota ? ' · ' + nota : ''), res);
  dibujar();
  return res;
}

function kmPara(a, b, texto) {
  const v = numeroCsv(texto);
  if (v !== null) return v;
  const k = E.conocidos.get(claveTramo(a, b));
  if (k) return k.km;
  const ia = E.info.get(a), ib = E.info.get(b);
  if (ia && ib && ia.lat !== null && ib.lat !== null) return Math.max(Math.round(haversineKm(ia.lat, ia.lon, ib.lat, ib.lon) * 1000), 1) / 1000;
  return null;
}

function conectarDesdeMenu(a, b, textoKm) {
  if (!a || !b) return mostrarResultado('CONECTAR', 'ERROR: elija origen y destino');
  const km = kmPara(a, b, textoKm);
  if (km === null) return mostrarResultado(`CONECTAR ${a} - ${b}`, 'ERROR: escriba los km (este escenario no tiene coordenadas)');
  ejecutar('CONECTAR', a, b, km);
  ocultarTarjeta();
}

// ---------------------------------------------------------------------
// Eventos del CSV
// ---------------------------------------------------------------------
function pintarEventos() {
  const t = $('#tablaEventos');
  t.innerHTML = '';
  if (!E.eventos.length) { t.innerHTML = '<tr><td style="color:var(--suave)">Este escenario no trae eventos.</td></tr>'; return; }
  E.eventos.forEach((ev, i) => {
    const tr = document.createElement('tr');
    tr.className = i < E.evIdx ? 'hecho' : (i === E.evIdx ? 'sig' : '');
    const datos = ev.b ? `${ev.a} - ${ev.b}` : ev.a;
    tr.innerHTML = `<td>${i + 1}</td><td><b></b><div></div>${ev.nota ? '<div style="color:var(--suave)"></div>' : ''}</td><td class="res"></td>`;
    tr.children[1].children[0].textContent = ev.evento;
    tr.children[1].children[1].textContent = datos;
    if (ev.nota) tr.children[1].children[2].textContent = ev.nota;
    if (ev.res !== null) { tr.children[2].textContent = ev.res; tr.children[2].classList.add(clase(ev.res)); }
    t.appendChild(tr);
  });
  const sig = t.querySelector('tr.sig');
  if (sig) sig.scrollIntoView({ block: 'nearest' });
}

function siguienteEvento() {
  if (E.evIdx >= E.eventos.length) return mostrarResultado('Eventos', 'Ya se ejecutaron todos los eventos. Use "Desde el inicio".');
  const ev = E.eventos[E.evIdx];
  ev.res = ejecutar(ev.evento, ev.a, ev.b, ev.km, ev.nota);
  E.evIdx++;
  pintarEventos();
}

function todosLosEventos() {
  const animar = $('#chkAnimar').checked, traza = $('#chkTraza').checked;
  $('#chkAnimar').checked = false; $('#chkTraza').checked = false;
  while (E.evIdx < E.eventos.length - 1) siguienteEvento();
  $('#chkTraza').checked = traza;
  if (E.evIdx < E.eventos.length) siguienteEvento();   // el último sí guarda sus pasos
  $('#chkAnimar').checked = animar;
}

// ---------------------------------------------------------------------
// Panel "Motor por dentro": código, pasos y árbol splay
// ---------------------------------------------------------------------
const lineasCache = {};
function lineaDe(archivo, metodo, trozo) {
  const clave = archivo + '#' + metodo + '#' + trozo;
  if (clave in lineasCache) return lineasCache[clave];
  const lineas = DATOS.java[archivo].split('\n');
  const cab = new RegExp('^\\s*(public|private|protected)[^;=(]*\\b' + metodo + '\\s*\\(');
  let i = lineas.findIndex(l => cab.test(l));
  let r = -1;
  if (i >= 0) for (let j = i; j < lineas.length; j++) if (lineas[j].includes(trozo)) { r = j; break; }
  lineasCache[clave] = r;
  return r;
}

function resaltarJava(linea) {
  const esc = (t) => t.replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;');
  const t = linea.trim();
  if (t.startsWith('*') || t.startsWith('/*') || t.startsWith('//')) return `<span class="c">${esc(linea)}</span>`;
  let codigo = linea, coment = '';
  const p = linea.indexOf('//');
  if (p >= 0) { codigo = linea.slice(0, p); coment = linea.slice(p); }
  let h = esc(codigo)
    .replace(/("[^"]*")/g, '<span class="st">$1</span>')
    .replace(/\b(public|private|protected|static|final|class|void|boolean|int|double|return|if|else|for|while|new|null|true|false|import|package|this|implements|switch|case|default|break)\b/g, '<span class="k">$1</span>')
    .replace(/\b(rotar|splay|access|makeRoot|findRoot|connected|link|cut|camino|empujar|actualizar|esRaizSplay)\b(?=\()/g, '<span class="m">$1</span>');
  return h + (coment ? `<span class="c">${esc(coment)}</span>` : '');
}

function mostrarArchivo(archivo) {
  E.archivo = archivo;
  $$('.pestanas button').forEach(b => b.classList.toggle('activa', b.dataset.archivo === archivo));
  const pre = $('#fuente');
  pre.innerHTML = DATOS.java[archivo].split('\n')
    .map((l, i) => `<div class="l" data-i="${i}"><span class="n">${i + 1}</span><span>${resaltarJava(l) || ' '}</span></div>`).join('');
}

function pintarPasos() {
  const ol = $('#pasos');
  ol.innerHTML = '';
  const frag = document.createDocumentFragment();
  E.pasos.forEach((p, i) => {
    const li = document.createElement('li');
    li.dataset.i = i;
    li.innerHTML = `<span class="i">${i + 1}</span><span></span>`;
    li.children[1].textContent = `${p.metodo}: ${p.mensaje}`;
    frag.appendChild(li);
  });
  ol.appendChild(frag);
  $('#tituloOp').textContent = E.titulo || 'Haga una operación para ver el Link-Cut Tree trabajando';
  if (!E.pasos.length && E.titulo) {
    const li = document.createElement('li');
    li.innerHTML = '<span class="i"></span><span style="color:var(--suave)">Sin pasos: la operación no llegó al motor (dato inválido) o los pasos están apagados.</span>';
    ol.appendChild(li);
  }
  actualizarContador();
}

function actualizarContador() {
  $('#contador').textContent = `${E.paso + 1} / ${E.pasos.length}`;
  $('#pPlay').textContent = E.reproduciendo ? '⏸' : '▶';
}

function irAPaso(i) {
  if (!E.pasos.length) { E.paso = -1; actualizarContador(); dibujarSplay(); dibujar(); return; }
  E.paso = Math.max(0, Math.min(E.pasos.length - 1, i));
  const p = E.pasos[E.paso];
  if (E.archivo !== p.archivo) mostrarArchivo(p.archivo);
  $$('#fuente .l.act').forEach(l => l.classList.remove('act'));
  const n = lineaDe(p.archivo, p.metodo, p.trozo);
  if (n >= 0) {
    const l = $(`#fuente .l[data-i="${n}"]`);
    l.classList.add('act');
    const pre = $('#fuente');
    pre.scrollTop = Math.max(0, l.offsetTop - pre.clientHeight / 2);
  }
  $$('#pasos li.act').forEach(l => l.classList.remove('act'));
  const li = $(`#pasos li[data-i="${E.paso}"]`);
  if (li) { li.classList.add('act'); const ol = $('#pasos'); if (li.offsetTop < ol.scrollTop || li.offsetTop > ol.scrollTop + ol.clientHeight - 24) ol.scrollTop = li.offsetTop - ol.clientHeight / 2; }
  actualizarContador();
  dibujarSplay();
  dibujar();
}

function reproducir() {
  if (!E.pasos.length) return;
  if (E.paso >= E.pasos.length - 1) irAPaso(0);
  const tic = () => {
    if (E.paso >= E.pasos.length - 1) { parar(); return; }
    irAPaso(E.paso + 1);
    E.reproduciendo = setTimeout(tic, Number($('#selVel').value));
  };
  E.reproduciendo = setTimeout(tic, Number($('#selVel').value));
  actualizarContador();
}
function parar() { if (E.reproduciendo) clearTimeout(E.reproduciendo); E.reproduciendo = null; if ($('#pPlay')) actualizarContador(); }

// Árbol splay del paso actual: orden en el splay = profundidad en la red
function dibujarSplay() {
  const cv = $('#splay'), caja = $('#splayCaja');
  const dpr = window.devicePixelRatio || 1;
  const W = caja.clientWidth, H = caja.clientHeight;
  if (!W || !H) return;
  cv.width = W * dpr; cv.height = H * dpr;
  const c = cv.getContext('2d');
  c.setTransform(dpr, 0, 0, dpr, 0, 0);
  c.clearRect(0, 0, W, H);
  c.fillStyle = '#93a3c0'; c.font = '12px ' + getComputedStyle(document.body).fontFamily;
  const p = E.paso >= 0 ? E.pasos[E.paso] : null;
  if (!p || !p.splay) {
    c.fillText('Árbol splay del camino preferido (aparece al reproducir los pasos)', 10, 20);
    return;
  }
  c.fillText('Splay del camino preferido · izquierda = más cerca de la FUENTE', 10, 16);
  if (p.splay.pathParent) { c.fillStyle = '#b388ff'; c.fillText('cuelga de ' + p.splay.pathParent + ' (path-parent)', 10, 32); }
  // recorrido en orden para x; profundidad para y
  const nodos = [];
  let prof = 0;
  const rec = (n, d, padre) => {
    if (!n) return;
    rec(n.izq, d + 1, n);
    n._x = nodos.length; n._y = d; n._p = padre; nodos.push(n); prof = Math.max(prof, d);
    rec(n.der, d + 1, n);
  };
  rec(p.splay.arbol, 0, null);
  const margen = 22, top = 52;
  const dx = Math.min(64, (W - 2 * margen) / Math.max(1, nodos.length));
  const dy = Math.min(46, (H - top - 34) / Math.max(1, prof));
  const X = (n) => margen + dx * (n._x + 0.5) + (W - 2 * margen - dx * nodos.length) / 2;
  const Y = (n) => top + n._y * dy;
  c.strokeStyle = '#3b4c72'; c.lineWidth = 1.5;
  for (const n of nodos) if (n._p) { c.beginPath(); c.moveTo(X(n._p), Y(n._p)); c.lineTo(X(n), Y(n)); c.stroke(); }
  const r = Math.max(6, Math.min(15, dx / 2.4));
  c.textAlign = 'center'; c.textBaseline = 'middle';
  for (const n of nodos) {
    const x = X(n), y = Y(n);
    const col = n.d === 1 ? '#e879f9' : n.d === 2 ? '#f6c945' : n.d === 3 ? '#4cc9f0' : null;
    c.beginPath();
    if (n.t === 'tramo') { c.moveTo(x, y - r * .85); c.lineTo(x + r * .85, y); c.lineTo(x, y + r * .85); c.lineTo(x - r * .85, y); c.closePath(); }
    else if (n.t === 'virtual') c.rect(x - r * .75, y - r * .75, r * 1.5, r * 1.5);
    else c.arc(x, y, r, 0, Math.PI * 2);
    c.fillStyle = col || (n.t === 'tramo' ? '#24324f' : n.t === 'virtual' ? '#2b3550' : '#16213a');
    c.fill();
    c.lineWidth = col ? 3 : 1.5; c.strokeStyle = col ? '#fff' : (n.t === 'tramo' ? '#8a96ad' : '#60a5fa'); c.stroke();
    if (dx >= 26) {
      c.fillStyle = col ? '#120a16' : '#e6ecf7';
      c.font = (n.t === 'tramo' ? '9px ' : 'bold 10px ') + 'system-ui, sans-serif';
      let et = n.t === 'tramo' ? n.km.toFixed(2) : n.t === 'virtual' ? (n.e === 'FUENTE' ? 'F' : 'F·') : n.e;
      if (et.length > 7) et = et.slice(0, 6) + '…';
      c.fillText(et, x, y + (n.t === 'tramo' || dx < 40 || n.t === 'virtual' ? 0 : 0));
    }
    if (n.inv) { c.fillStyle = '#ff9f1c'; c.font = 'bold 11px system-ui'; c.fillText('↺', x + r + 5, y - r); }
  }
  c.textAlign = 'left'; c.textBaseline = 'alphabetic';
  c.fillStyle = '#93a3c0'; c.font = '11px system-ui, sans-serif';
  c.fillText('○ vértice   ◇ tramo (km)   □ FUENTE/enlace   ↺ inversión pendiente', 10, H - 6);
  if (p.splay.recortado) c.fillText('(árbol recortado a 90 nodos)', W - 170, 16);
}

// ---------------------------------------------------------------------
// Mapa: cámara pan/zoom y dibujo
// ---------------------------------------------------------------------
const lienzo = $('#lienzo');
const ctx = lienzo.getContext('2d');
let pedido = false;
const aPantalla = (x, y) => [x * E.cam.s + E.cam.tx, y * E.cam.s + E.cam.ty];
const aMundo = (px, py) => [(px - E.cam.tx) / E.cam.s, (py - E.cam.ty) / E.cam.s];

function tamLienzo() {
  const caja = $('#mapaCuerpo');
  const dpr = window.devicePixelRatio || 1;
  lienzo.width = Math.max(1, caja.clientWidth * dpr);
  lienzo.height = Math.max(1, caja.clientHeight * dpr);
}

function ajustar() {
  E.camManual = false;
  tamLienzo();
  const W = lienzo.clientWidth, H = lienzo.clientHeight;
  if (!E.pos.size || !W || !H) return;
  const xs = [...E.pos.values()].map(p => p.x), ys = [...E.pos.values()].map(p => p.y);
  const x0 = Math.min(...xs), x1 = Math.max(...xs), y0 = Math.min(...ys), y1 = Math.max(...ys);
  const ancho = Math.max(x1 - x0, 1e-6), alto = Math.max(y1 - y0, 1e-6);
  const derecha = 0;
  E.cam.s = Math.min((W - 120 - derecha) / ancho, (H - 110) / alto);
  E.cam.tx = (W - derecha) / 2 - (x0 + x1) / 2 * E.cam.s;
  E.cam.ty = H / 2 - (y0 + y1) / 2 * E.cam.s;
  dibujar();
}

function zoom(f, px, py) {
  const W = lienzo.clientWidth, H = lienzo.clientHeight;
  if (px === undefined) { px = W / 2; py = H / 2; }
  const [wx, wy] = aMundo(px, py);
  E.cam.s = Math.max(1e-3, Math.min(1e6, E.cam.s * f));
  E.cam.tx = px - wx * E.cam.s; E.cam.ty = py - wy * E.cam.s;
  E.camManual = true;
  dibujar();
}

function dibujar() {
  if (pedido) return;
  pedido = true;
  requestAnimationFrame(() => { pedido = false; dibujarYa(); });
}

function tieneLuzVista(id) { return E.zona.has(id); }
function colorZona(id) { return E.zona.has(id) ? COLORES_ZONA[E.zona.get(id) % COLORES_ZONA.length] : '#6b7280'; }

function dibujarYa() {
  const dpr = window.devicePixelRatio || 1;
  const W = lienzo.clientWidth, H = lienzo.clientHeight;
  if (lienzo.width !== Math.round(W * dpr) || lienzo.height !== Math.round(H * dpr)) tamLienzo();
  ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
  ctx.fillStyle = '#0b1220'; ctx.fillRect(0, 0, W, H);
  // cuadrícula tipo plano de calles
  const pasoPx = 70, bruto = pasoPx / E.cam.s, pot = Math.pow(10, Math.floor(Math.log10(bruto)));
  const paso = [1, 2, 5, 10].map(m => m * pot).find(v => v >= bruto) || bruto;
  const [mx0, my0] = aMundo(0, 0), [mx1, my1] = aMundo(W, H);
  ctx.strokeStyle = '#131d33'; ctx.lineWidth = 1;
  ctx.beginPath();
  for (let x = Math.floor(mx0 / paso) * paso; x <= mx1; x += paso) { const [px] = aPantalla(x, 0); ctx.moveTo(px, 0); ctx.lineTo(px, H); }
  for (let y = Math.floor(my0 / paso) * paso; y <= my1; y += paso) { const [, py] = aPantalla(0, y); ctx.moveTo(0, py); ctx.lineTo(W, py); }
  ctx.stroke();
  if (E.geo) {
    ctx.fillStyle = '#41506e'; ctx.font = '11px system-ui, sans-serif';
    ctx.fillText(`cuadrícula: ${paso >= 1 ? paso + ' km' : Math.round(paso * 1000) + ' m'}`, 10, H - 10);
  }

  const activos = new Map(E.red.tramos().map(([a, b, km]) => [claveTramo(a, b), { a, b, km }]));
  const foco = new Set();
  const focoOrden = new Map();
  if (E.paso >= 0 && E.pasos[E.paso]) E.pasos[E.paso].foco.forEach((r, i) => {
    const k = r.tipo === 'tramo' ? 't:' + r.clave : r.tipo === 'nodo' ? 'n:' + r.id : null;
    if (k) { foco.add(k); if (!focoOrden.has(k)) focoOrden.set(k, i + 1); }
  });
  const verKm = $('#chkKm').checked;

  // tramos abiertos (punteados)
  ctx.setLineDash([6, 6]); ctx.lineWidth = 2; ctx.strokeStyle = '#5b6680';
  for (const [k, t] of E.conocidos) {
    if (activos.has(k) || !E.pos.has(t.a) || !E.pos.has(t.b)) continue;
    const [x1, y1] = aPantalla(E.pos.get(t.a).x, E.pos.get(t.a).y), [x2, y2] = aPantalla(E.pos.get(t.b).x, E.pos.get(t.b).y);
    ctx.beginPath(); ctx.moveTo(x1, y1); ctx.lineTo(x2, y2); ctx.stroke();
  }
  ctx.setLineDash([]);
  // tramos activos
  for (const [k, t] of activos) {
    const [x1, y1] = aPantalla(E.pos.get(t.a).x, E.pos.get(t.a).y), [x2, y2] = aPantalla(E.pos.get(t.b).x, E.pos.get(t.b).y);
    const enRuta = E.ruta && E.ruta.claves.has(k);
    if (foco.has('t:' + k)) { ctx.strokeStyle = 'rgba(232,121,249,.55)'; ctx.lineWidth = 12; ctx.beginPath(); ctx.moveTo(x1, y1); ctx.lineTo(x2, y2); ctx.stroke(); }
    if (enRuta) { ctx.strokeStyle = 'rgba(255,255,255,.25)'; ctx.lineWidth = 10; ctx.beginPath(); ctx.moveTo(x1, y1); ctx.lineTo(x2, y2); ctx.stroke(); }
    ctx.strokeStyle = enRuta ? '#ffffff' : (tieneLuzVista(t.a) ? colorZona(t.a) : '#4b5563');
    ctx.lineWidth = enRuta ? 4 : 2.6;
    ctx.beginPath(); ctx.moveTo(x1, y1); ctx.lineTo(x2, y2); ctx.stroke();
    if (verKm && Math.hypot(x2 - x1, y2 - y1) > 80) {
      const mx = (x1 + x2) / 2, my = (y1 + y2) / 2, txt = Number(t.km).toFixed(t.km < 1 ? 3 : 2);
      ctx.font = '10px system-ui, sans-serif';
      const w = ctx.measureText(txt).width + 6;
      ctx.fillStyle = 'rgba(11,18,32,.85)'; ctx.fillRect(mx - w / 2, my - 7, w, 14);
      ctx.fillStyle = '#9fb0cf'; ctx.textAlign = 'center'; ctx.textBaseline = 'middle'; ctx.fillText(txt, mx, my);
      ctx.textAlign = 'left'; ctx.textBaseline = 'alphabetic';
    }
  }
  // nodos
  const verIds = $('#chkIds').checked;
  const escalaNodo = Math.max(0.7, Math.min(1.25, (E.largoTipico || 1) * E.cam.s / 18));
  const etiquetas = [];
  for (const n of E.info.values()) {
    const p = E.pos.get(n.id); if (!p) continue;
    const [x, y] = aPantalla(p.x, p.y);
    if (x < -40 || y < -40 || x > W + 40 || y > H + 40) continue;
    const luz = tieneLuzVista(n.id);
    const k = 'n:' + n.id;
    let r;
    if (n.tipo === 'SUBESTACION') {
      r = 13 * Math.max(escalaNodo, 0.8);
      ctx.fillStyle = colorZona(n.id); roundRect(x - r, y - r, 2 * r, 2 * r, 5); ctx.fill();
      ctx.lineWidth = 2; ctx.strokeStyle = '#0b1220'; ctx.stroke();
      ctx.fillStyle = '#1b1500'; ctx.font = `bold ${Math.round(r * 1.2)}px system-ui`; ctx.textAlign = 'center'; ctx.textBaseline = 'middle';
      ctx.fillText('⚡', x, y + 1); ctx.textAlign = 'left'; ctx.textBaseline = 'alphabetic';
    } else if (n.tipo === 'POSTE') {
      r = 5.5 * escalaNodo;
      ctx.beginPath(); ctx.arc(x, y, r, 0, Math.PI * 2);
      ctx.fillStyle = luz ? '#cbd5e1' : '#4b5563'; ctx.fill();
      ctx.lineWidth = 1.5; ctx.strokeStyle = luz ? colorZona(n.id) : '#1f2937'; ctx.stroke();
    } else {
      r = 7.5 * escalaNodo;
      ctx.beginPath(); ctx.arc(x, y, r, 0, Math.PI * 2);
      ctx.fillStyle = luz ? '#34d399' : '#f87171'; ctx.fill();
      ctx.lineWidth = 1.5; ctx.strokeStyle = '#0b1220'; ctx.stroke();
      if (!luz) { ctx.strokeStyle = '#2a0a0a'; ctx.lineWidth = 2; ctx.beginPath(); ctx.moveTo(x - r * .5, y - r * .5); ctx.lineTo(x + r * .5, y + r * .5); ctx.moveTo(x + r * .5, y - r * .5); ctx.lineTo(x - r * .5, y + r * .5); ctx.stroke(); }
    }
    if (E.ruta && E.ruta.nodos.has(n.id)) { ctx.beginPath(); ctx.arc(x, y, r + 4, 0, Math.PI * 2); ctx.strokeStyle = '#fff'; ctx.lineWidth = 2; ctx.stroke(); }
    if (foco.has(k)) {
      ctx.beginPath(); ctx.arc(x, y, r + 8, 0, Math.PI * 2); ctx.strokeStyle = '#e879f9'; ctx.lineWidth = 3; ctx.stroke();
      ctx.fillStyle = '#e879f9'; ctx.font = 'bold 11px system-ui'; ctx.fillText(String(focoOrden.get(k)), x + r + 8, y - r - 4);
    }
    const iSel = E.sel.indexOf(n.id);
    if (iSel >= 0) {
      ctx.beginPath(); ctx.arc(x, y, r + 5, 0, Math.PI * 2); ctx.strokeStyle = '#60a5fa'; ctx.lineWidth = 3; ctx.stroke();
      ctx.fillStyle = '#60a5fa'; ctx.font = 'bold 11px system-ui'; ctx.fillText(E.sel.length > 1 ? (iSel ? 'B' : 'A') : '●', x - r - 14, y - r - 2);
    }
    if (verIds) {
      const prio = (n.tipo === 'SUBESTACION' ? 4 : 0) + (iSel >= 0 ? 8 : 0) + (foco.has(k) ? 6 : 0) + (E.ruta && E.ruta.nodos.has(n.id) ? 3 : 0) + (n.tipo === 'POSTE' ? 1 : 0);
      etiquetas.push({ texto: n.id, x: x + r + 3, y: y + r + 10, prio, negrita: n.tipo === 'SUBESTACION',
        color: n.tipo === 'CLIENTE' ? (luz ? '#d1fae5' : '#fecaca') : '#e6ecf7' });
    }
  }
  // etiquetas: primero las importantes; se omite la que se encima con otra
  etiquetas.sort((p, q) => q.prio - p.prio);
  const puestas = [];
  for (const e of etiquetas) {
    ctx.font = (e.negrita ? 'bold 12px ' : '11px ') + 'system-ui, sans-serif';
    const w = ctx.measureText(e.texto).width, caja = [e.x - 1, e.y - 11, e.x + w + 1, e.y + 2];
    if (puestas.some(c => caja[0] < c[2] && caja[2] > c[0] && caja[1] < c[3] && caja[3] > c[1])) continue;
    puestas.push(caja);
    ctx.fillStyle = 'rgba(11,18,32,.7)'; ctx.fillRect(caja[0], caja[1], w + 2, 13);
    ctx.fillStyle = e.color; ctx.fillText(e.texto, e.x, e.y);
  }
}

function roundRect(x, y, w, h, r) {
  ctx.beginPath(); ctx.moveTo(x + r, y); ctx.lineTo(x + w - r, y); ctx.quadraticCurveTo(x + w, y, x + w, y + r);
  ctx.lineTo(x + w, y + h - r); ctx.quadraticCurveTo(x + w, y + h, x + w - r, y + h); ctx.lineTo(x + r, y + h);
  ctx.quadraticCurveTo(x, y + h, x, y + h - r); ctx.lineTo(x, y + r); ctx.quadraticCurveTo(x, y, x + r, y); ctx.closePath();
}

// Qué hay bajo el cursor: nodo, tramo activo o tramo abierto
function tocar(px, py) {
  let mejor = null, dmin = 14;
  for (const [id, p] of E.pos) {
    const [x, y] = aPantalla(p.x, p.y);
    const d = Math.hypot(x - px, y - py);
    if (d < dmin) { dmin = d; mejor = { tipo: 'nodo', id }; }
  }
  if (mejor) return mejor;
  const activos = new Set(E.red.tramos().map(([a, b]) => claveTramo(a, b)));
  dmin = 8;
  for (const [k, t] of E.conocidos) {
    if (!E.pos.has(t.a) || !E.pos.has(t.b)) continue;
    const [x1, y1] = aPantalla(E.pos.get(t.a).x, E.pos.get(t.a).y), [x2, y2] = aPantalla(E.pos.get(t.b).x, E.pos.get(t.b).y);
    const L = (x2 - x1) ** 2 + (y2 - y1) ** 2;
    const u = L ? Math.max(0, Math.min(1, ((px - x1) * (x2 - x1) + (py - y1) * (y2 - y1)) / L)) : 0;
    const d = Math.hypot(px - (x1 + u * (x2 - x1)), py - (y1 + u * (y2 - y1)));
    if (d < dmin) { dmin = d; mejor = { tipo: activos.has(k) ? 'tramo' : 'abierto', clave: k, t }; }
  }
  return mejor;
}

// ---------------------------------------------------------------------
// Tarjeta del elemento tocado y relleno del menú
// ---------------------------------------------------------------------
function seccionAbierta() {
  const d = $$('#menuCuerpo details[open]').find(x => ['conectar', 'cortar', 'luz', 'zona'].includes(x.dataset.sec));
  return d || null;
}
function abrirSeccion(nombre) {
  $$('#menuCuerpo details').forEach(d => { if (['conectar', 'cortar', 'luz', 'zona', 'nodo', 'csv'].includes(d.dataset.sec)) d.open = d.dataset.sec === nombre; });
  if (!$('#main').classList.contains('menuAbierto')) alternarMenu();
}
// soloVacios: al abrir un bloque no se pisa lo que el usuario ya escribió
function rellenar(soloVacios) {
  const d = seccionAbierta();
  if (!d) return;
  const poner = (inp, v) => { if (inp && (!soloVacios || !inp.value)) inp.value = v || ''; };
  poner(d.querySelector('[data-slot=U]'), E.sel[E.sel.length - 1]);
  poner(d.querySelector('[data-slot=A]'), E.sel[0]);
  poner(d.querySelector('[data-slot=B]'), E.sel[1]);
}

function boton(texto, fn, pri) {
  const b = document.createElement('button');
  b.className = 'btn chico' + (pri ? ' pri' : ''); b.textContent = texto; b.onclick = fn;
  return b;
}
function mostrarTarjeta(titulo, sub, botones) {
  const t = $('#tarjeta');
  t.querySelector('.t').textContent = titulo;
  t.querySelector('.s').textContent = sub;
  const caja = t.querySelector('.b'); caja.innerHTML = '';
  botones.forEach(b => caja.appendChild(b));
  t.style.display = 'block';
}
function ocultarTarjeta() { $('#tarjeta').style.display = 'none'; }

function alTocar(px, py) {
  if (E.colocando) {
    const [x, y] = aMundo(px, py);
    const id = E.colocando;
    E.pos.set(id, { x, y });
    const info = E.info.get(id);
    if (E.geo) { const g = E.geo.aGeo(x, y); info.lat = g.lat; info.lon = g.lon; }
    E.colocando = null; lienzo.classList.remove('colocando'); $('#aviso').style.display = 'none';
    E.sel = [id]; dibujar();
    mostrarResultado('Agregar nodo', `OK: ${id} ubicado. Ahora conéctelo (opción 4).`);
    abrirSeccion('conectar'); rellenar();
    return;
  }
  const h = tocar(px, py);
  if (!h) { ocultarTarjeta(); return; }
  if (h.tipo === 'nodo') {
    if (E.sel[E.sel.length - 1] !== h.id) { E.sel.push(h.id); if (E.sel.length > 2) E.sel.shift(); }
    rellenar();
    const n = E.info.get(h.id);
    const luz = tieneLuzVista(h.id);
    const zona = luz ? E.red.subestaciones[E.zona.get(h.id)] : null;
    const otros = E.sel.length === 2 ? E.sel[0] : null;
    const bs = [
      boton('¿Tiene luz?', () => ejecutar('LUZ', h.id, '', ''), true),
      boton('Ruta', () => ejecutar('RUTA', h.id, '', ''), true),
    ];
    if (otros && otros !== h.id) {
      bs.push(boton(`Conectar con ${otros}`, () => { abrirSeccion('conectar'); rellenar(); conectarDesdeMenu(otros, h.id, ''); }));
      bs.push(boton(`¿Misma zona que ${otros}?`, () => ejecutar('ZONA', otros, h.id, '')));
    }
    bs.push(boton('Limpiar selección', () => { E.sel = []; rellenar(); ocultarTarjeta(); dibujar(); }));
    mostrarTarjeta(`${h.id} · ${n.tipo.toLowerCase()}`, luz ? `En el mapa: zona de ${zona}` : 'En el mapa: sin luz', bs);
  } else if (h.tipo === 'tramo') {
    E.sel = [h.t.a, h.t.b];
    abrirSeccion('cortar'); rellenar();
    mostrarTarjeta(`Tramo ${h.t.a} – ${h.t.b}`, `${Number(h.t.km).toFixed(3)} km · activo`, [
      boton('✂ Cortar este tramo', () => { ejecutar('CORTAR', h.t.a, h.t.b, ''); ocultarTarjeta(); }, true),
      boton('Cerrar', ocultarTarjeta),
    ]);
  } else {
    E.sel = [h.t.a, h.t.b];
    abrirSeccion('conectar'); rellenar(); $('#conKm').value = h.t.km;
    mostrarTarjeta(`Tramo abierto ${h.t.a} – ${h.t.b}`, `${Number(h.t.km).toFixed(3)} km · desconectado`, [
      boton('⚡ Conectar este tramo', () => conectarDesdeMenu(h.t.a, h.t.b, String(h.t.km)), true),
      boton('Cerrar', ocultarTarjeta),
    ]);
  }
  dibujar();
}

// ---------------------------------------------------------------------
// Estado inferior, paneles y menú
// ---------------------------------------------------------------------
function pintarStats() {
  if (!E.red) return;
  const clientes = E.red.clientes.length;
  const sinLuz = E.red.clientes.filter(id => !E.zona.has(id)).length;
  const ms = E.ultimoMs !== undefined ? ` · última operación ${E.ultimoMs.toFixed(2)} ms` : '';
  $('#stats').textContent = `${E.red.numeroNodos()} nodos · ${E.red.tramos().length} tramos activos · ${sinLuz}/${clientes} clientes sin luz${ms}`;
}

function alternarMenu() {
  const m = $('#main');
  m.classList.toggle('menuAbierto');
  $('#btnMenu').setAttribute('aria-expanded', m.classList.contains('menuAbierto'));
  setTimeout(() => { tamLienzo(); dibujar(); dibujarSplay(); }, 200);
}

function guardarPaneles() {
  try { localStorage.setItem('redluz-v2-paneles', JSON.stringify($$('.panel').map(p => [p.id, p.classList.contains('colapsado')]))); } catch (e) { /* sin almacenamiento */ }
}
function restaurarMaximizado() { $$('.panel').forEach(p => p.classList.remove('oculto')); }
function relayout() { setTimeout(() => { tamLienzo(); dibujar(); dibujarSplay(); }, 200); }

// ---------------------------------------------------------------------
// Eventos de la interfaz
// ---------------------------------------------------------------------
function conectarInterfaz() {
  $('#selEscenario').onchange = (e) => cargarEscenario(DATOS.escenarios.find(s => s.id === e.target.value));
  $('#btnReiniciar').onclick = () => cargarEscenario(E.esc);
  $('#btnAjustar').onclick = ajustar;
  $('#btnMenu').onclick = alternarMenu;
  $('#chkKm').onchange = dibujar; $('#chkIds').onchange = dibujar;

  $('#evSiguiente').onclick = siguienteEvento;
  $('#evTodos').onclick = todosLosEventos;
  $('#evReiniciar').onclick = () => cargarEscenario(E.esc);

  $('#btnConectar').onclick = () => conectarDesdeMenu($('#conA').value.trim(), $('#conB').value.trim(), $('#conKm').value);
  $('#btnCortar').onclick = () => ejecutar('CORTAR', $('#corA').value, $('#corB').value, '');
  $('#btnLuz').onclick = () => ejecutar('LUZ', $('#luzId').value, '', '');
  $('#btnRuta').onclick = () => ejecutar('RUTA', $('#luzId').value, '', '');
  $('#btnZona').onclick = () => ejecutar('ZONA', $('#zonA').value, $('#zonB').value, '');
  $('#btnAfectados').onclick = () => ejecutar('AFECTADOS', '', '', '');
  $('#btnNodo').onclick = () => {
    const id = $('#nodId').value.trim(), tipo = $('#nodTipo').value;
    if (!id || /\s/.test(id)) return mostrarResultado('Agregar nodo', 'ERROR: dato inválido (id sin espacios)');
    const r = operar(`agregarNodo(${id}, ${tipo})`, () => E.red.agregarNodo(id, tipo));
    if (r !== 'OK') return mostrarResultado(`Agregar nodo ${id}`, textoResultado(r));
    E.info.set(id, { id, tipo, lat: null, lon: null });
    llenarDatalist(); recalcularZonas();
    E.colocando = id; lienzo.classList.add('colocando');
    const a = $('#aviso'); a.textContent = `Haga clic en el mapa para ubicar ${id}`; a.style.display = 'block';
  };
  $('#btnCargar').onclick = async () => {
    const leer = (inp) => inp.files[0] ? inp.files[0].text() : Promise.resolve('');
    const [nodos, tramos, eventos] = await Promise.all([leer($('#fNodos')), leer($('#fTramos')), leer($('#fEventos'))]);
    if (!nodos) return mostrarResultado('Cargar CSV', 'ERROR: elija al menos el archivo de nodos');
    let esc = DATOS.escenarios.find(s => s.id === 'propio');
    if (!esc) { esc = { id: 'propio', nombre: 'Mis CSV' }; DATOS.escenarios.push(esc); llenarEscenarios(); }
    Object.assign(esc, { nodos, tramos, eventos, descripcion: 'Archivos cargados desde su PC: ' + [$('#fNodos'), $('#fTramos'), $('#fEventos')].filter(i => i.files[0]).map(i => i.files[0].name).join(', ') });
    cargarEscenario(esc);
  };
  // un solo bloque de operación abierto a la vez
  $$('#menuCuerpo details').forEach(d => d.addEventListener('toggle', () => {
    if (d.open && ['conectar', 'cortar', 'luz', 'zona', 'nodo', 'csv'].includes(d.dataset.sec)) {
      $$('#menuCuerpo details').forEach(o => { if (o !== d && ['conectar', 'cortar', 'luz', 'zona', 'nodo', 'csv'].includes(o.dataset.sec)) o.open = false; });
      rellenar(true);
    }
  }));

  // reproductor
  $('#pPrimero').onclick = () => { parar(); irAPaso(0); };
  $('#pAnterior').onclick = () => { parar(); irAPaso(E.paso - 1); };
  $('#pSiguiente').onclick = () => { parar(); irAPaso(E.paso + 1); };
  $('#pUltimo').onclick = () => { parar(); irAPaso(E.pasos.length - 1); };
  $('#pPlay').onclick = () => (E.reproduciendo ? parar() : reproducir());
  $('#pasos').onclick = (e) => { const li = e.target.closest('li'); if (li && li.dataset.i) { parar(); irAPaso(Number(li.dataset.i)); } };
  $$('.pestanas button').forEach(b => b.onclick = () => { mostrarArchivo(b.dataset.archivo); if (E.paso >= 0 && E.pasos[E.paso].archivo === b.dataset.archivo) irAPaso(E.paso); });

  // paneles
  $$('[data-colapsar]').forEach(b => b.onclick = () => { restaurarMaximizado(); $('#' + b.dataset.colapsar).classList.toggle('colapsado'); guardarPaneles(); relayout(); });
  $$('[data-maximizar]').forEach(b => b.onclick = () => {
    const id = b.dataset.maximizar;
    const yaMax = $$('.panel').some(p => p.classList.contains('oculto'));
    restaurarMaximizado();
    if (!yaMax) $$('.panel').forEach(p => { if (p.id !== id) p.classList.add('oculto'); else p.classList.remove('colapsado'); });
    relayout();
  });
  try {
    const g = JSON.parse(localStorage.getItem('redluz-v2-paneles') || '[]');
    g.forEach(([id, col]) => { const p = document.getElementById(id); if (p) p.classList.toggle('colapsado', col); });
  } catch (e) { /* sin almacenamiento */ }

  // cámara
  let arrastre = null;
  lienzo.addEventListener('pointerdown', (e) => { arrastre = { x: e.clientX, y: e.clientY, tx: E.cam.tx, ty: E.cam.ty, movio: false }; lienzo.setPointerCapture(e.pointerId); });
  lienzo.addEventListener('pointermove', (e) => {
    if (!arrastre) {
      const r = lienzo.getBoundingClientRect();
      lienzo.style.cursor = E.colocando ? 'crosshair' : (tocar(e.clientX - r.left, e.clientY - r.top) ? 'pointer' : '');
      return;
    }
    const dx = e.clientX - arrastre.x, dy = e.clientY - arrastre.y;
    if (Math.abs(dx) + Math.abs(dy) > 4) { arrastre.movio = true; lienzo.classList.add('arrastrando'); }
    if (arrastre.movio) { E.cam.tx = arrastre.tx + dx; E.cam.ty = arrastre.ty + dy; E.camManual = true; dibujar(); }
  });
  lienzo.addEventListener('pointerup', (e) => {
    const r = lienzo.getBoundingClientRect();
    if (arrastre && !arrastre.movio) alTocar(e.clientX - r.left, e.clientY - r.top);
    arrastre = null; lienzo.classList.remove('arrastrando');
  });
  lienzo.addEventListener('wheel', (e) => {
    e.preventDefault();
    const r = lienzo.getBoundingClientRect();
    zoom(Math.exp(-e.deltaY * 0.0015), e.clientX - r.left, e.clientY - r.top);
  }, { passive: false });
  new ResizeObserver(() => { if (E.camManual) { tamLienzo(); dibujar(); } else ajustar(); }).observe($('#mapaCuerpo'));
  new ResizeObserver(() => dibujarSplay()).observe($('#splayCaja'));

  document.addEventListener('keydown', (e) => {
    if (e.target.matches('input, select, textarea')) return;
    if (e.key === '0') ajustar();
    else if (e.key === '+' || e.key === '=') zoom(1.25);
    else if (e.key === '-') zoom(0.8);
    else if (e.key === 'ArrowRight') { parar(); irAPaso(E.paso + 1); }
    else if (e.key === 'ArrowLeft') { parar(); irAPaso(E.paso - 1); }
    else if (e.key === ' ') { e.preventDefault(); E.reproduciendo ? parar() : reproducir(); }
    else if (e.key === 'e' || e.key === 'E') siguienteEvento();
    else if (e.key === 'Escape') { restaurarMaximizado(); relayout(); ocultarTarjeta(); if (E.colocando) { E.colocando = null; lienzo.classList.remove('colocando'); $('#aviso').style.display = 'none'; } }
  });
}

// ---------------------------------------------------------------------
llenarEscenarios();
conectarInterfaz();
mostrarArchivo('RedElectrica');
cargarEscenario(DATOS.escenarios[0]);
