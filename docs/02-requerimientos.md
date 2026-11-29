# 2. Requerimientos

## Requerimientos funcionales

| ID | Requerimiento | Rol | Servicio |
|---|---|---|---|
| RF-01 | Registrarse eligiendo rol (Solicitante o Desarrollador). El rol Admin nunca es autoasignable | Público | Cognito + ms-usuarios |
| RF-02 | Iniciar y cerrar sesión con Cognito (Authorization Code + PKCE) | Todos | Cognito + SPA |
| RF-03 | Ver el propio perfil | Todos | ms-usuarios |
| RF-04 | Publicar una solicitud de app (título, descripción, tipo de app) | Solicitante | ms-solicitudes |
| RF-05 | Listar mis solicitudes con su estado | Solicitante | ms-solicitudes |
| RF-06 | Listar las solicitudes disponibles (`PUBLICADA`) | Desarrollador | ms-solicitudes |
| RF-07 | Aceptar una solicitud disponible. Solo un desarrollador puede tomarla | Desarrollador | ms-solicitudes |
| RF-08 | Listar mis trabajos asignados | Desarrollador | ms-solicitudes |
| RF-09 | Marcar como entregada una solicitud propia en estado `ACEPTADA` | Desarrollador | ms-solicitudes |
| RF-10 | Pagar una solicitud `ENTREGADA` con tarjeta (pasarela simulada, precio fijo 50.000 CLP) | Solicitante | ms-payments |
| RF-11 | Recibir un rechazo claro cuando la tarjeta es rechazada o inválida | Solicitante | ms-payments |
| RF-12 | Al aprobarse el pago, registrar la compra y pasar la solicitud a `PAGADA` | Sistema | Kafka → c_compras / c_desbloqueo → Lambdas |
| RF-13 | Listar mis compras | Solicitante | ms-payments |
| RF-14 | Descargar la app solo si la solicitud está `PAGADA` | Solicitante | ms-solicitudes |
| RF-15 | Ver todas las solicitudes de la plataforma | Admin | ms-solicitudes |
| RF-16 | Pedir un informe general y recibirlo por correo | Admin | BFF → SNS → SQS → Lambdas |
| RF-17 | Ver el historial de informes y su estado | Admin | BFF |
| RF-18 | Registrar cada operación (quién, qué, cuándo, sobre qué entidad) | Sistema | Kafka → c_logs → golden-log-writer → DynamoDB |
| RF-19 | Consultar la auditoría filtrando por día, usuario y tipo de evento, con paginación | Admin | golden-audit-reader |

## Requerimientos no funcionales

| ID | Categoría | Requerimiento | Cómo se cumple |
|---|---|---|---|
| RNF-01 | Seguridad | Solo usuarios autenticados acceden a la API, y cada ruta exige su rol | JWT authorizer en API Gateway + `@PreAuthorize` por rol en cada servicio |
| RNF-02 | Seguridad | Los servicios no se pueden usar saltándose el Gateway | `ApiSecretFilter`: sin el header `x-api-secret` que inyecta el Gateway, la respuesta es `401` |
| RNF-03 | Seguridad | Defensa en profundidad del token | Cada servicio revalida firma, issuer, `client_id` y `token_use=access` |
| RNF-04 | Seguridad | Los datos de tarjeta no se almacenan | Solo se guardan los últimos 4 dígitos. `PaymentRequest.toString()` enmascara la tarjeta |
| RNF-05 | Seguridad | Los secretos no viven en el código | Van en variables de entorno (`.env` en las EC2, configuración de las Lambdas), nunca en el repo ni en el front |
| RNF-06 | Rendimiento | El usuario no espera procesos pesados | El informe responde `202` y se procesa de forma asíncrona. El pago responde cuando Kafka confirma el evento |
| RNF-07 | Confiabilidad | Un evento duplicado no duplica datos | Idempotencia por `eventId`: `attribute_not_exists` en DynamoDB, `on_conflict=event_id` en `compra` y updates condicionales en `solicitud` |
| RNF-08 | Confiabilidad | No se pierden pagos | Productor Kafka con `acks=all` e idempotencia. Si el evento no se confirma, el pago responde `503` |
| RNF-09 | Disponibilidad | Los servicios se recuperan solos | `restart: unless-stopped` en Docker Compose y healthcheck de Kafka |
| RNF-10 | Escalabilidad | El procesamiento del pago se puede escalar por partes | Topics con 2 particiones y un consumer group por responsabilidad (`logs`, `compras`, `desbloqueo`) |
| RNF-11 | Mantenibilidad | Todo cambio pasa por pruebas antes de desplegarse | Un workflow por repo con job `test` (GitHub-hosted) seguido de `deploy` (self-hosted) |
| RNF-12 | Observabilidad | Se puede seguir un evento de punta a punta | Kafka UI, logs de CloudWatch, auditoría en DynamoDB y logs de los contenedores |
| RNF-13 | Usabilidad | La UI se actualiza sin recargar ni hacer polling constante | Refrescos programados tras cada acción (3 s, 8 s y 15 s) y botón "Actualizar" |
| RNF-14 | Costo | Operar dentro de la capa gratuita y los créditos del Lab | Instancias t2/t3.small, Supabase Free, Vercel Hobby, DynamoDB on-demand |
| RNF-15 | Portabilidad | Cada servicio corre igual en cualquier máquina | Dockerfile por servicio y Docker Compose por EC2 |
