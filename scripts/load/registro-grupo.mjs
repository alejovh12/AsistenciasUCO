// PB-03: un grupo completo registra su asistencia por QR a la vez, cada estudiante con su propia cuenta.
//
// Solo laboratorio (localhost / *.localhost) y sin dependencias: Node 22 o superior. Recorre el camino real: login por el
// BFF del PDP, token por Authorization Code + PKCE, toma abierta y QR proyectado por el docente titular, y registro de
// cada estudiante (GET /auth/me y POST /estudiante/asistencia-qr). ESCRIBE asistencias: usar una sesión de prueba y
// respaldar antes la base.
//
//   $env:E2E_LAB_PASSWORD = '<clave común de prueba>'
//   node scripts/load/registro-grupo.mjs --sesion <uuid> --docente <usuario> --estudiantes <archivo, un usuario por línea>
//        [--ventana 0] segundos en que se reparten las llegadas (0 = todos en el mismo instante)
//        [--rondas 1]  tomas seguidas sobre la misma sesión
//
// Nunca imprime la clave ni los tokens. Termina con código 1 si algún registro falla.
import http from 'node:http';
import { createHash, randomBytes } from 'node:crypto';
import { readFileSync } from 'node:fs';
import { parseArgs } from 'node:util';

const { values: a } = parseArgs({
  options: {
    sesion: { type: 'string' }, docente: { type: 'string' }, estudiantes: { type: 'string' },
    ventana: { type: 'string', default: '0' }, rondas: { type: 'string', default: '1' },
    api: { type: 'string', default: 'http://localhost:8080/api/v1' }, spa: { type: 'string', default: 'http://localhost:4200' },
    pdp: { type: 'string', default: 'http://localhost:18080' },
    emisor: { type: 'string', default: 'http://keycloak.localhost:19090/realms/security-baseline' },
    cliente: { type: 'string', default: 'asistencias-uco-spa' },
  },
});
const clave = process.env.E2E_LAB_PASSWORD;
if (!a.sesion || !a.docente || !a.estudiantes || !clave) {
  console.error('Faltan --sesion, --docente, --estudiantes o la variable E2E_LAB_PASSWORD.');
  process.exit(2);
}
for (const url of [a.api, a.spa, a.pdp, a.emisor]) {
  if (!/^(localhost|127\.0\.0\.1|.+\.localhost)$/.test(new URL(url).hostname)) throw new Error(`Solo hosts locales: ${url}`);
}

const agente = new http.Agent({ keepAlive: true, maxSockets: 200 });
const aLocal = (_h, o, cb) => (o.all ? cb(null, [{ address: '127.0.0.1', family: 4 }]) : cb(null, '127.0.0.1', 4));

function pedir(url, { method = 'GET', headers = {}, body } = {}) {
  return new Promise((ok, mal) => {
    const req = http.request(url, { method, headers, agent: agente, lookup: aLocal, timeout: 60_000 }, (res) => {
      const partes = [];
      res.on('data', (p) => partes.push(p));
      res.on('end', () => ok({ estado: res.statusCode, cab: res.headers, texto: Buffer.concat(partes).toString('utf8') }));
      res.on('error', mal);
    });
    req.on('timeout', () => req.destroy(new Error('tiempo agotado')));
    req.on('error', mal);
    req.end(body);
  });
}

/** Navegador mínimo: cookies por host y redirecciones, hasta volver a la SPA. */
function navegador() {
  const cookies = new Map();
  return async function ir(url, opciones = {}) {
    for (let i = 0; i < 15; i++) {
      const u = new URL(url);
      const propias = [...(cookies.get(u.hostname) ?? new Map())].map(([k, v]) => `${k}=${v}`).join('; ');
      const r = await pedir(url, { ...opciones, headers: { ...opciones.headers, ...(propias && { Cookie: propias }) } });
      for (const c of r.cab['set-cookie'] ?? []) {
        const [, k, v] = /^([^=]+)=([^;]*)/.exec(c);
        if (!cookies.has(u.hostname)) cookies.set(u.hostname, new Map());
        if (/max-age=0(;|$)/i.test(c) || v === '') cookies.get(u.hostname).delete(k);
        else cookies.get(u.hostname).set(k, v);
      }
      if (r.estado < 300 || r.estado >= 400) return { url, ...r };
      url = new URL(r.cab.location, url).href;
      if (url.startsWith(a.spa)) return { url, estado: 200, texto: '' };
      opciones = {};
    }
    throw new Error('demasiadas redirecciones');
  };
}

const formulario = (datos) => ({
  method: 'POST',
  headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
  body: new URLSearchParams(datos).toString(),
});

async function obtenerToken(usuario) {
  const ir = navegador();
  const login = await ir(`${a.pdp}/oauth2/authorization/keycloak?return_to=${encodeURIComponent(`${a.spa}/login`)}`);
  const accion = /action="([^"]+)"/.exec(login.texto)?.[1]?.replaceAll('&amp;', '&');
  if (!accion) throw new Error(`${usuario}: sin formulario de ingreso (${login.estado})`);
  const vuelta = await ir(accion, formulario({ username: usuario, password: clave, credentialId: '' }));
  if (!vuelta.url.startsWith(a.spa)) throw new Error(`${usuario}: no pudo ingresar (${vuelta.estado})`);
  const verificador = randomBytes(48).toString('base64url');
  const redireccion = `${a.spa}/login`;
  const autorizar = new URLSearchParams({
    client_id: a.cliente, response_type: 'code', scope: 'openid email profile', redirect_uri: redireccion, state: 'x', prompt: 'none',
    code_challenge: createHash('sha256').update(verificador).digest('base64url'), code_challenge_method: 'S256',
  });
  const codigo = new URL((await ir(`${a.emisor}/protocol/openid-connect/auth?${autorizar}`)).url).searchParams.get('code');
  if (!codigo) throw new Error(`${usuario}: el emisor no devolvió código`);
  const r = await pedir(`${a.emisor}/protocol/openid-connect/token`, formulario({
    grant_type: 'authorization_code', client_id: a.cliente, code: codigo, redirect_uri: redireccion, code_verifier: verificador,
  }));
  return JSON.parse(r.texto).access_token;
}

async function api(token, metodo, ruta, cuerpo) {
  const t0 = performance.now();
  let r;
  try {
    r = await pedir(a.api + ruta, {
      method: metodo,
      headers: { Authorization: `Bearer ${token}`, Accept: 'application/json', ...(cuerpo && { 'Content-Type': 'application/json' }) },
      body: cuerpo && JSON.stringify(cuerpo),
    });
  } catch (e) {
    r = { estado: 0, texto: JSON.stringify({ mensajeUsuario: e.message }) };
  }
  let json = {};
  try { json = JSON.parse(r.texto); } catch { /* respuesta sin JSON */ }
  return { estado: r.estado, ms: performance.now() - t0, json };
}

const exigir = (r, que) => {
  if (r.estado >= 300 || r.estado === 0) throw new Error(`${que}: ${r.estado} ${r.json.codigo ?? ''} ${r.json.mensajeUsuario ?? ''}`);
  return r.json.datos;
};
const pct = (v, p) => Math.round(v.toSorted((x, y) => x - y)[Math.min(v.length - 1, Math.ceil((p / 100) * v.length) - 1)]);
const contar = (v) => v.reduce((m, k) => ({ ...m, [k]: (m[k] ?? 0) + 1 }), {});
const esperar = (ms) => new Promise((s) => setTimeout(s, ms));

const usuarios = readFileSync(a.estudiantes, 'utf8').split(/\r?\n/).map((l) => l.trim()).filter(Boolean);
const docente = await obtenerToken(a.docente);
const tokens = [];
const pendientes = [...usuarios];
const sinToken = [];
const tLogin = performance.now();
await Promise.all(Array.from({ length: 5 }, async () => {
  for (let u = pendientes.shift(); u; u = pendientes.shift()) {
    try { tokens.push(await obtenerToken(u)); } catch (e) { sinToken.push(e.message); }
  }
}));
console.log(`Ingresos: ${tokens.length} de ${usuarios.length} en ${Math.round((performance.now() - tLogin) / 1000)} s`);
sinToken.forEach((m) => console.log(`  ${m}`));

let fallos = sinToken.length;
for (let ronda = 1; ronda <= Number(a.rondas); ronda++) {
  const toma = exigir(await api(docente, 'POST', `/sesiones/${a.sesion}/tomas`, { modo: 'QR' }), 'abrir toma');
  const idToma = toma.idToma ?? toma.id;
  const qr = exigir(await api(docente, 'POST', `/tomas/${idToma}/qr`), 'proyectar QR');
  const codigo = /[\w-]{43}(?=$|[&#/])/.exec(qr.urlAsistencia)?.[0];
  if (!codigo) throw new Error('la respuesta del QR no trae el código en urlAsistencia');
  const inicio = performance.now();
  const res = await Promise.all(tokens.map(async (token, i) => {
    await esperar((Number(a.ventana) * 1000 * i) / tokens.length);
    const yo = await api(token, 'GET', '/auth/me');
    return { yo, reg: await api(token, 'POST', '/estudiante/asistencia-qr', { token: codigo }) };
  }));
  const total = performance.now() - inicio;
  const malos = res.filter((r) => r.reg.estado !== 201);
  fallos += malos.length;
  const ms = res.map((r) => r.reg.ms);
  console.log(`Ronda ${ronda}: registrados ${res.length - malos.length} de ${res.length} en ${(total / 1000).toFixed(1)} s` +
    ` | registro ms p50=${pct(ms, 50)} p95=${pct(ms, 95)} max=${pct(ms, 100)}` +
    ` | auth/me p95=${pct(res.map((r) => r.yo.ms), 95)} ${JSON.stringify(contar(res.map((r) => r.yo.estado)))}` +
    ` | estados ${JSON.stringify(contar(res.map((r) => `${r.reg.estado}${r.reg.estado === 201 ? '' : ` ${r.reg.json.codigo ?? r.reg.json.mensajeUsuario ?? ''}`}`)))}`);
  exigir(await api(docente, 'POST', `/tomas/${idToma}/cierre`, { marcarAusentes: false }), 'cerrar toma');
}
agente.destroy();
process.exitCode = fallos ? 1 : 0;
