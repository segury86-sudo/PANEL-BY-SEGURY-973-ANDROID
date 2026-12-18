const $ = (s) => document.querySelector(s);
let latestStatus = null, latestNetwork = null, latestProcesses = null;
let events = [];

function event(message) {
  events.unshift({ time: new Date().toISOString(), message });
  if (events.length > 100) events.length = 100;
}
function show(name) {
  document.querySelectorAll('.view').forEach(v => v.classList.toggle('hidden', v.id !== 'view-' + name));
  document.querySelectorAll('[data-view]').forEach(b => b.classList.toggle('active', b.dataset.view === name));
}
document.querySelectorAll('[data-view]').forEach(b => b.addEventListener('click', () => show(b.dataset.view)));

function fmtTime(seconds) {
  let s = Math.max(0, Math.floor(Number(seconds) || 0));
  const d = Math.floor(s / 86400), h = Math.floor(s % 86400 / 3600), m = Math.floor(s % 3600 / 60);
  return d ? `${d}d ${h}h` : h ? `${h}h ${m}m` : `${m}m ${s % 60}s`;
}
function nativeCall(fn, arg) {
  if (!window.SeguryNative || typeof window.SeguryNative[fn] !== 'function') throw Error('Puente Android no disponible.');
  const raw = arg === undefined ? window.SeguryNative[fn]() : window.SeguryNative[fn](arg);
  const result = JSON.parse(raw);
  if (result && result.ok === false) throw Error(result.error || 'La operación no se pudo completar.');
  return result;
}
function refreshStatus() {
  try {
    const s = nativeCall('status');
    latestStatus = s;
    $('#connection').textContent = 'APP NATIVA ONLINE';
    $('#serverState').textContent = 'ONLINE';
    $('#serverState').classList.remove('error');
    $('#serverHost').textContent = 'Android · ' + s.model;
    $('#cpu').textContent = s.cpuCores + ' núcleos';
    $('#cpuModel').textContent = s.architecture + ' · uso no expuesto';
    $('#ram').textContent = (s.usedRam / 1073741824).toFixed(2) + ' GB';
    $('#ramDetail').textContent = `de ${(s.totalRam / 1073741824).toFixed(2)} GB · ${s.ramPercent}% usado`;
    $('#ramBar').style.width = Math.max(0, Math.min(100, s.ramPercent)) + '%';
    $('#uptime').textContent = fmtTime(s.appUptimeSeconds);
    $('#systemUptime').textContent = 'Actividad de esta aplicación';
    $('#platform').textContent = `Android ${s.android} · API ${s.sdk}`;
    $('#arch').textContent = s.architecture;
    $('#load').textContent = 'No disponible mediante esta API';
    $('#netCount').textContent = s.networkInterfaces;
    $('#node').textContent = 'No utiliza Node.js';
    $('#hostname').textContent = s.manufacturer + ' ' + s.model;
    $('#lastUpdate').textContent = new Date(s.timestamp).toLocaleTimeString('es-MX');
    event('Lectura de estado Android');
  } catch (e) {
    $('#connection').textContent = 'ERROR NATIVO';
    $('#serverState').textContent = 'ERROR';
    $('#serverState').classList.add('error');
    $('#serverHost').textContent = e.message;
  }
}
function refreshNetwork() {
  const box = $('#networkData');
  box.textContent = 'Consultando interfaces Android…';
  try {
    const d = nativeCall('network');
    latestNetwork = d;
    box.replaceChildren();
    if (!d.interfaces.length) {
      box.textContent = 'Android no reportó interfaces accesibles.';
      return;
    }
    const table = document.createElement('table');
    const head = document.createElement('thead');
    head.innerHTML = '<tr><th>INTERFAZ</th><th>DIRECCIÓN</th><th>FAMILIA</th><th>ESTADO</th></tr>';
    table.append(head);
    const body = document.createElement('tbody');
    d.interfaces.forEach(n => {
      const tr = document.createElement('tr');
      [n.name, n.address, n.family, n.up ? 'ACTIVA' : 'INACTIVA'].forEach(v => {
        const td = document.createElement('td');
        td.textContent = String(v);
        tr.append(td);
      });
      body.append(tr);
    });
    table.append(body);
    const wrap = document.createElement('div');
    wrap.className = 'tablewrap';
    wrap.append(table);
    box.append(wrap);
    event('Interfaces de red consultadas');
  } catch (e) {
    box.textContent = e.message;
  }
}
function refreshProcesses() {
  const info = $('#processInfo');
  $('#processRows').replaceChildren();
  try {
    const p = nativeCall('processes');
    latestProcesses = p;
    info.textContent = p.reason + ' ' + p.scope;
    event('Consulta de procesos: visibilidad limitada por Android');
  } catch (e) {
    info.textContent = e.message;
  }
}
$('#refreshNet').onclick = refreshNetwork;
$('#refreshProc').onclick = refreshProcesses;

$('#checks').addEventListener('change', () => {
  const all = [...$('#checks input')], n = all.filter(x => x.checked).length;
  $('#auditBar').style.width = (n / all.length * 100) + '%';
  $('#auditOut').textContent = `${n} de ${all.length} controles marcados · avance de checklist, no certificación.`;
  event('Checklist actualizado');
});
function cryptoAction(kind) {
  const text = $('#cryptoText').value;
  if (text.length > 8000) { $('#cryptoOut').textContent = 'Máximo 8000 caracteres.'; return; }
  try {
    const r = nativeCall(kind, text);
    $('#cryptoOut').textContent = r.hash || r.base64 || r.text || '';
    event(kind + ' ejecutado en Android');
  } catch (e) { $('#cryptoOut').textContent = e.message; }
}
$('#hash').onclick = () => cryptoAction('hash');
$('#encode').onclick = () => cryptoAction('encode');
$('#decode').onclick = () => cryptoAction('decode');

const terminal = $('#terminalOut');
function print(line) {
  terminal.textContent += '\n' + line;
  const lines = terminal.textContent.split('\n');
  if (lines.length > 100) terminal.textContent = lines.slice(-100).join('\n');
  terminal.scrollTop = terminal.scrollHeight;
}
$('#cmdForm').addEventListener('submit', e => {
  e.preventDefault();
  const cmd = $('#cmd').value.trim().toLowerCase();
  $('#cmd').value = '';
  if (!cmd) return;
  print('segury@android:~$ ' + cmd);
  if (cmd === 'help') print('Comandos: help | status | network | processes | clear');
  else if (cmd === 'clear') terminal.textContent = 'Terminal local de diagnóstico limpia.';
  else if (cmd === 'status') { refreshStatus(); print('Estado Android actualizado.'); }
  else if (cmd === 'network') { refreshNetwork(); print('Consulta de interfaces completada.'); }
  else if (cmd === 'processes') { refreshProcesses(); print('Consulta limitada por el aislamiento Android.'); }
  else print('Comando no reconocido. Escribe help.');
  event('Comando interno: ' + cmd);
});
$('#export').onclick = () => {
  try {
    refreshStatus();
    refreshNetwork();
    refreshProcesses();
    const data = {
      application: 'Panel By Segury-973',
      core: 'SEGURY-SYSTEMS_CORE',
      generatedAt: new Date().toISOString(),
      status: latestStatus,
      network: latestNetwork,
      processes: latestProcesses,
      events: events.slice()
    };
    const json = JSON.stringify(data, null, 2);
    $('#reportOut').textContent = json;
    if (!window.SeguryNative || typeof window.SeguryNative.saveReport !== 'function') {
      throw Error('Guardado nativo no disponible en este entorno.');
    }
    if (!window.SeguryNative.saveReport(json)) throw Error('No se pudo iniciar el guardado del informe.');
    event('Selector de guardado JSON abierto');
  } catch (e) {
    $('#reportOut').textContent = 'No se pudo preparar el informe: ' + e.message;
  }
};

refreshStatus();
refreshNetwork();
refreshProcesses();
setInterval(() => { if (document.visibilityState === 'visible') refreshStatus(); }, 5000);
