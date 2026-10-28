// Local test without AWS: node lambdas/_test/run.mjs
import assert from 'node:assert/strict';
import net from 'node:net';

process.env.SUPABASE_URL = 'https://fake.supabase.co';
process.env.SUPABASE_SERVICE_KEY = 'k';
process.env.GMAIL_USER = 'admin@correo.cl';

const calls = [];
let reportStatus = 'PENDIENTE';
globalThis.fetch = async (url, options = {}) => {
  const u = String(url);
  calls.push({ url: u, options });
  const ok = (body, total) => ({ ok: true, status: 200, headers: { get: () => `0-0/${total}` }, json: async () => body, text: async () => '' });
  if (options.method === 'POST' || options.method === 'PATCH') return { ok: true, status: 201, text: async () => '' };
  if (u.includes('/informe?')) return ok([{ estado: reportStatus }], 1);
  if (u.includes('/solicitud?')) return ok([{ id: 1, titulo: 'App <b>web</b>', tipo_app: 'WEB', estado: 'ABIERTA', creada_en: '2026-10-01T10:00:00Z' }], 5);
  if (u.includes('/postulacion?')) return ok([{ id: 9, solicitud_id: 1, precio_propuesto: 150000, creada_en: '2026-10-02T10:00:00Z' }], 3);
  if (u.includes('/registro_informe?')) return ok([{ usuario_nombre: 'Ana Admin', fecha_solicitud: '2026-10-14T13:00:00Z' }], 2);
  return { ok: false, status: 500, text: async () => 'unexpected' };
};

const event = {
  eventId: '11111111-1111-1111-1111-111111111111', tipo: 'INFORME_SOLICITADO', informeId: 7,
  solicitanteSub: 'sub-1', solicitanteNombre: 'Ana Admin', email: 'ana@correo.cl',
  tipoInforme: 'RESUMEN_GENERAL', solicitadoEn: '2026-10-14T13:00:00Z',
};
const snsWrapped = { Records: [{ messageId: 'm1', body: JSON.stringify({ Message: JSON.stringify(event) }) }] };
const raw = { Records: [{ messageId: 'm2', body: JSON.stringify(event) }] };

const lambda1 = await import('../lambda-1-register-request/index.mjs');
const lambda2 = await import('../lambda-2-generate-report/index.mjs');

// Lambda 1: stores user and date (SNS-wrapped and raw bodies)
for (const sqsEvent of [snsWrapped, raw]) {
  calls.length = 0;
  const result = await lambda1.handler(sqsEvent);
  assert.deepEqual(result.batchItemFailures, []);
  const post = calls.find((c) => c.options.method === 'POST');
  assert.ok(post.url.includes('/registro_informe'));
  assert.match(post.options.headers.Prefer, /ignore-duplicates/);
  const row = JSON.parse(post.options.body);
  assert.equal(row.usuario_nombre, 'Ana Admin');
  assert.equal(row.fecha_solicitud, event.solicitadoEn);
  assert.equal(row.event_id, event.eventId);
}

// Lambda 1: Supabase fails -> the message is reported as failed
const fetchOk = globalThis.fetch;
globalThis.fetch = async () => ({ ok: false, status: 500, text: async () => 'boom' });
assert.deepEqual((await lambda1.handler(snsWrapped)).batchItemFailures, [{ itemIdentifier: 'm1' }]);
globalThis.fetch = fetchOk;

// Lambda 2: builds the HTML, "sends" it and marks the report as generated
const sent = [];
calls.length = 0;
await lambda2.processEvent(event, { send: async (message) => sent.push(message) });
assert.equal(sent.length, 1);
assert.equal(sent[0].to, 'ana@correo.cl');
assert.equal(sent[0].from, 'admin@correo.cl');
assert.match(sent[0].html, /Solicitudes en la plataforma: <b>5<\/b>/);
assert.match(sent[0].html, /Ana Admin/);
assert.ok(!sent[0].html.includes('<b>web</b>'), 'database content must be escaped');
assert.match(sent[0].html, /&lt;b&gt;web&lt;\/b&gt;/);
const patch = calls.find((c) => c.options.method === 'PATCH');
assert.equal(JSON.parse(patch.options.body).estado, 'GENERADO');

// Lambda 2: idempotent (already generated -> no second email)
reportStatus = 'GENERADO';
sent.length = 0;
await lambda2.processEvent(event, { send: async (message) => sent.push(message) });
assert.equal(sent.length, 0);
reportStatus = 'PENDIENTE';

// Lambda 2: no recipient -> ERROR and no retry
calls.length = 0;
await lambda2.processEvent({ ...event, email: null }, { send: async (message) => sent.push(message) });
assert.equal(sent.length, 0);
assert.equal(JSON.parse(calls.find((c) => c.options.method === 'PATCH').options.body).estado, 'ERROR');

// Lambda 2: if sending fails the message is retried (not marked as generated)
calls.length = 0;
await assert.rejects(lambda2.processEvent(event, { send: async () => { throw new Error('SMTP rejected the email'); } }));
assert.ok(!calls.some((c) => c.options.method === 'PATCH'));

// Real SMTP client against a local fake SMTP server (no TLS, test only)
async function fakeServer({ rejectPassword = false } = {}) {
  const log = { commands: [], data: '' };
  const server = net.createServer((socket) => {
    let dataMode = false;
    let buffer = '';
    socket.write('220 fake smtp\r\n');
    socket.on('data', (chunk) => {
      buffer += chunk.toString('utf8');
      if (dataMode) {
        if (buffer.endsWith('\r\n.\r\n')) { log.data = buffer; buffer = ''; dataMode = false; socket.write('250 ok\r\n'); }
        return;
      }
      let index;
      while ((index = buffer.indexOf('\r\n')) >= 0) {
        const line = buffer.slice(0, index); buffer = buffer.slice(index + 2);
        log.commands.push(line);
        if (line.startsWith('EHLO')) socket.write('250-fake smtp\r\n250 AUTH LOGIN\r\n');
        else if (line === 'AUTH LOGIN') socket.write('334 VXNlcm5hbWU6\r\n');
        else if (log.commands.at(-2) === 'AUTH LOGIN') socket.write('334 UGFzc3dvcmQ6\r\n');
        else if (log.commands.at(-3) === 'AUTH LOGIN') socket.write(rejectPassword ? '535 invalid credentials\r\n' : '235 ok\r\n');
        else if (line.startsWith('MAIL FROM') || line.startsWith('RCPT TO')) socket.write('250 ok\r\n');
        else if (line === 'DATA') { dataMode = true; socket.write('354 go on\r\n'); }
        else if (line === 'QUIT') socket.end('221 bye\r\n');
      }
    });
  });
  await new Promise((resolve) => server.listen(0, '127.0.0.1', resolve));
  return { server, log, port: server.address().port };
}

{
  const { server, log, port } = await fakeServer();
  await lambda2.sendViaSmtp(
    { user: 'admin@correo.cl', password: 'abcd efgh ijkl mnop', from: 'admin@correo.cl', to: 'ana@correo.cl', subject: 'Informe áéí', html: '<h1>Hola ñandú</h1>' },
    { host: '127.0.0.1', port, secure: false });
  server.close();
  assert.ok(log.commands.includes('AUTH LOGIN'));
  assert.ok(log.commands.includes(Buffer.from('admin@correo.cl').toString('base64')));
  assert.ok(log.commands.includes(Buffer.from('abcdefghijklmnop').toString('base64')), 'the password is sent without spaces');
  assert.ok(log.commands.includes('RCPT TO:<ana@correo.cl>'));
  const base64 = log.data.split('\r\n\r\n')[1].replace(/\r\n/g, '').replace(/\.$/, '');
  assert.equal(Buffer.from(base64, 'base64').toString('utf8'), '<h1>Hola ñandú</h1>');
  assert.match(log.data, /Content-Type: text\/html; charset=UTF-8/);
  assert.match(log.data, /Subject: =\?UTF-8\?B\?/);
}
{
  const { server, port } = await fakeServer({ rejectPassword: true });
  await assert.rejects(
    lambda2.sendViaSmtp({ user: 'a@b.cl', password: 'bad', from: 'a@b.cl', to: 'c@d.cl', subject: 's', html: 'h' },
      { host: '127.0.0.1', port, secure: false }),
    /535/);
  server.close();
}
await assert.rejects(
  lambda2.sendViaSmtp({ user: 'a@b.cl', password: 'x', from: 'a@b.cl', to: 'x@y.cl\r\nBcc: z@w.cl', subject: 's', html: 'h' }),
  /Invalid email address/);

console.log('OK: lambda 1 (record) and lambda 2 (HTML + SMTP email): success, duplicate, no recipient, send failure and SMTP client');
