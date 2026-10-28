// Lambda 1: records who requested the report and when.
// Triggered by SQS queue 1. Stores one row in the Supabase table registro_informe (REST API).

const { SUPABASE_URL, SUPABASE_SERVICE_KEY } = process.env;

const headers = () => ({
  apikey: SUPABASE_SERVICE_KEY,
  Authorization: `Bearer ${SUPABASE_SERVICE_KEY}`,
  'Content-Type': 'application/json',
});

export function parseEvent(body) {
  const parsed = JSON.parse(body);
  return typeof parsed.Message === 'string' ? JSON.parse(parsed.Message) : parsed;
}

export async function processEvent(event) {
  const response = await fetch(`${SUPABASE_URL}/rest/v1/registro_informe?on_conflict=event_id`, {
    method: 'POST',
    headers: { ...headers(), Prefer: 'resolution=ignore-duplicates,return=minimal' },
    body: JSON.stringify({
      event_id: event.eventId,
      usuario_nombre: event.solicitanteNombre ?? event.email ?? event.solicitanteSub,
      usuario_email: event.email ?? null,
      fecha_solicitud: event.solicitadoEn,
    }),
  });
  if (!response.ok) {
    throw new Error(`Supabase responded ${response.status}: ${await response.text()}`);
  }
  console.log(`Recorded report ${event.informeId} requested by ${event.solicitanteNombre} (${event.solicitadoEn})`);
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
