// Lambda 2: builds the HTML report from Supabase data and emails it (Gmail over SMTP).
// Triggered by SQS queue 2. No external libraries: the SMTP client lives in this file.
// Environment variables: SUPABASE_URL, SUPABASE_SERVICE_KEY,
//                        GMAIL_USER (your Gmail address), GMAIL_APP_PASSWORD (16-character app password),
//                        MAIL_TO (optional: fallback recipient when the event has no email)

import net from 'node:net';
import tls from 'node:tls';
import { randomUUID } from 'node:crypto';

const { SUPABASE_URL, SUPABASE_SERVICE_KEY, MAIL_TO } = process.env;

const headers = () => ({
  apikey: SUPABASE_SERVICE_KEY,
  Authorization: `Bearer ${SUPABASE_SERVICE_KEY}`,
  'Content-Type': 'application/json',
});

export function parseEvent(body) {
  const parsed = JSON.parse(body);
  return typeof parsed.Message === 'string' ? JSON.parse(parsed.Message) : parsed;
}

const isEmail = (value) => typeof value === 'string' && value.includes('@');

// Reads rows and the total count of a table. A missing table (404) is treated as empty.
async function readTable(table, query) {
  const response = await fetch(`${SUPABASE_URL}/rest/v1/${table}?${query}`, {
    headers: { ...headers(), Prefer: 'count=exact' },
  });
  if (response.status === 404) return { rows: [], total: 0 };
  if (!response.ok) {
    throw new Error(`Supabase responded ${response.status} reading ${table}: ${await response.text()}`);
  }
  const total = Number(response.headers.get('content-range')?.split('/')[1] ?? 0) || 0;
  return { rows: await response.json(), total };
}

async function updateReport(eventId, changes) {
  const response = await fetch(`${SUPABASE_URL}/rest/v1/informe?event_id=eq.${eventId}`, {
    method: 'PATCH',
    headers: { ...headers(), Prefer: 'return=minimal' },
    body: JSON.stringify(changes),
  });
  if (!response.ok) {
    throw new Error(`Supabase responded ${response.status} updating the report: ${await response.text()}`);
  }
}

const escapeHtml = (value) =>
  String(value ?? '').replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));

const formatDate = (iso) => (iso ? new Date(iso).toLocaleString('es-CL', { timeZone: 'America/Santiago' }) : '');

const renderTable = (titles, rows) =>
  `<table style="border-collapse:collapse;width:100%;font-size:14px">` +
  `<tr>${titles.map((t) => `<th style="text-align:left;border-bottom:2px solid #1d3557;padding:6px">${escapeHtml(t)}</th>`).join('')}</tr>` +
  (rows.length
    ? rows.map((row) => `<tr>${row.map((cell) => `<td style="border-bottom:1px solid #ddd;padding:6px">${escapeHtml(cell)}</td>`).join('')}</tr>`).join('')
    : `<tr><td colspan="${titles.length}" style="padding:6px;color:#777">Sin datos</td></tr>`) +
  `</table>`;

export function buildHtml(event, data) {
  const { requests, proposals, records } = data;
  return `<!doctype html><html lang="es"><body style="font-family:Arial,sans-serif;color:#222;max-width:720px;margin:auto">
<h1 style="color:#1d3557">Informe Golden-Oddjobs</h1>
<p>Solicitado por <b>${escapeHtml(event.solicitanteNombre ?? event.email)}</b> el ${escapeHtml(formatDate(event.solicitadoEn))}.<br>
Generado el ${escapeHtml(formatDate(new Date().toISOString()))}.</p>
<h2>Resumen</h2>
<ul><li>Solicitudes en la plataforma: <b>${requests.total}</b></li>
<li>Postulaciones recibidas: <b>${proposals.total}</b></li>
<li>Informes solicitados hasta ahora: <b>${records.total}</b></li></ul>
<h2>Últimas solicitudes</h2>
${renderTable(['#', 'Título', 'Tipo', 'Estado', 'Creada'], requests.rows.map((r) => [r.id, r.titulo, r.tipo_app, r.estado, formatDate(r.creada_en)]))}
<h2>Últimas postulaciones</h2>
${renderTable(['#', 'Solicitud', 'Precio propuesto', 'Fecha'], proposals.rows.map((p) => [p.id, p.solicitud_id, p.precio_propuesto, formatDate(p.creada_en)]))}
<h2>Últimos informes pedidos</h2>
${renderTable(['Usuario', 'Fecha'], records.rows.map((r) => [r.usuario_nombre, formatDate(r.fecha_solicitud)]))}
</body></html>`;
}

// ---------- Minimal SMTP client (Gmail, implicit TLS on port 465) ----------
const toBase64 = (text) => Buffer.from(text, 'utf8').toString('base64');

function createReplyReader(socket) {
  let buffer = '';
  let lines = [];
  let failure = null;
  const queue = [];
  const waiting = [];
  socket.setEncoding('utf8');
  socket.on('data', (chunk) => {
    buffer += chunk;
    let index;
    while ((index = buffer.indexOf('\r\n')) >= 0) {
      const line = buffer.slice(0, index);
      buffer = buffer.slice(index + 2);
      lines.push(line);
      if (/^\d{3}( |$)/.test(line)) { // the last line of a reply has a space after the code
        const reply = { code: Number(line.slice(0, 3)), text: lines.join('\n') };
        lines = [];
        const waiter = waiting.shift();
        if (waiter) waiter.resolve(reply); else queue.push(reply);
      }
    }
  });
  const fail = (err) => {
    failure = failure ?? err;
    while (waiting.length) waiting.shift().reject(failure);
  };
  socket.on('error', fail);
  socket.on('close', () => fail(new Error('SMTP: connection closed')));
  return () => {
    if (queue.length) return Promise.resolve(queue.shift());
    if (failure) return Promise.reject(failure);
    return new Promise((resolve, reject) => waiting.push({ resolve, reject }));
  };
}

export function buildMessage({ from, to, subject, html }) {
  const body = toBase64(html).replace(/(.{76})/g, '$1\r\n');
  return [
    `From: "Golden-Oddjobs" <${from}>`,
    `To: <${to}>`,
    `Subject: =?UTF-8?B?${toBase64(subject)}?=`,
    `Date: ${new Date().toUTCString()}`,
    `Message-ID: <${randomUUID()}@goldenoddjobs>`,
    'MIME-Version: 1.0',
    'Content-Type: text/html; charset=UTF-8',
    'Content-Transfer-Encoding: base64',
    '',
    body,
  ].join('\r\n');
}

export async function sendViaSmtp({ user, password, from, to, subject, html },
  { host = 'smtp.gmail.com', port = 465, secure = true } = {}) {
  if (!user || !password) throw new Error('GMAIL_USER or GMAIL_APP_PASSWORD is missing from the environment variables');
  if (/[\r\n<>]/.test(to) || /[\r\n<>]/.test(from)) throw new Error('Invalid email address');

  const socket = secure ? tls.connect({ host, port, servername: host }) : net.connect({ host, port });
  socket.setTimeout(20000, () => socket.destroy(new Error('SMTP: timed out')));
  const nextReply = createReplyReader(socket);
  const expectCode = async (...codes) => {
    const reply = await nextReply();
    if (!codes.includes(reply.code)) throw new Error(`SMTP expected ${codes.join('/')} but received: ${reply.text}`);
  };
  const say = (line) => socket.write(`${line}\r\n`);

  try {
    await expectCode(220);
    say('EHLO goldenoddjobs.lambda'); await expectCode(250);
    say('AUTH LOGIN'); await expectCode(334);
    say(toBase64(user)); await expectCode(334);
    say(toBase64(password.replace(/\s+/g, ''))); await expectCode(235); // Google shows the password with spaces
    say(`MAIL FROM:<${from}>`); await expectCode(250);
    say(`RCPT TO:<${to}>`); await expectCode(250, 251);
    say('DATA'); await expectCode(354);
    socket.write(`${buildMessage({ from, to, subject, html })}\r\n.\r\n`); await expectCode(250);
    say('QUIT');
  } finally {
    socket.end();
  }
}

async function sendViaGmail({ from, to, subject, html }) {
  await sendViaSmtp({
    user: process.env.GMAIL_USER,
    password: process.env.GMAIL_APP_PASSWORD,
    from, to, subject, html,
  });
}

export async function processEvent(event, { send = sendViaGmail } = {}) {
  const current = await readTable('informe', `select=estado&event_id=eq.${event.eventId}`);
  if (current.rows[0]?.estado === 'GENERADO') {
    console.log(`Report ${event.eventId} was already generated, skipping`);
    return;
  }

  const recipient = isEmail(event.email) ? event.email : MAIL_TO;
  if (!isEmail(recipient)) {
    await updateReport(event.eventId, { estado: 'ERROR', resumen: 'No hay correo de destino para enviar el informe' });
    console.error(`Report ${event.eventId}: no recipient`);
    return; // retrying would not help
  }

  const data = {
    requests: await readTable('solicitud', 'select=id,titulo,tipo_app,estado,creada_en&order=creada_en.desc&limit=25'),
    proposals: await readTable('postulacion', 'select=id,solicitud_id,precio_propuesto,creada_en&order=creada_en.desc&limit=25'),
    records: await readTable('registro_informe', 'select=usuario_nombre,fecha_solicitud&order=fecha_solicitud.desc&limit=10'),
  };
  const html = buildHtml(event, data);

  await send({ from: process.env.GMAIL_USER, to: recipient, subject: 'Informe Golden-Oddjobs', html });

  const summary = `Solicitudes: ${data.requests.total}. Postulaciones: ${data.proposals.total}. Enviado a ${recipient}.`;
  await updateReport(event.eventId, { estado: 'GENERADO', resumen: summary, generado_en: new Date().toISOString() });
  console.log(`Report ${event.informeId} sent to ${recipient}`);
}

export const handler = async (sqsEvent) => {
  const failedItems = [];
  for (const record of sqsEvent.Records ?? []) {
    try {
      await processEvent(parseEvent(record.body));
    } catch (err) {
      console.error('Error processing', record.messageId, err);
      failedItems.push({ itemIdentifier: record.messageId });
    }
  }
  return { batchItemFailures: failedItems };
};
