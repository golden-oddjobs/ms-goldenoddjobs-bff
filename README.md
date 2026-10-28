# ms-goldenoddjobs-bff

BFF (Backend For Frontend) de **Golden-Oddjobs**. Recibe la petición de generar un informe, la publica en un broker y responde de inmediato; el trabajo pesado lo hacen dos Lambdas de forma asíncrona.

Proyecto del ramo **Desarrollo Cloud Native I (DSY1107)**, Duoc UC.

## Flujo

1. El **administrador** pulsa "Generar informe" en el front (Vercel).
2. La petición pasa por **API Gateway**, que valida el JWT de Cognito e inyecta el header secreto `x-api-secret`.
3. El **BFF** (EC2) comprueba que el token pertenece al grupo `ADMIN`, guarda el informe como `PENDIENTE`, publica un evento en **SNS** y responde `202 Solicitud recibida con éxito`.
4. SNS entrega el mismo evento a **dos colas SQS**:

| Cola | Lambda | Trabajo |
|---|---|---|
| 1 | `informe-registrar` (`lambdas/lambda-1-register-request`) | Guarda en Supabase **quién** pidió el informe y **cuándo** (tabla `registro_informe`) |
| 2 | `informe-generar` (`lambdas/lambda-2-generate-report`) | Lee Supabase, genera el informe en **HTML**, lo **envía por correo** (Gmail por SMTP) y marca el informe `GENERADO` |

```mermaid
flowchart LR
    F["Front (Vercel)"] -- "JWT" --> G["API Gateway<br/>JWT Cognito + x-api-secret"]
    G --> B["BFF (EC2)<br/>solo ADMIN"]
    B -- "evento" --> S(("SNS"))
    S --> Q1["SQS 1"]
    S --> Q2["SQS 2"]
    Q1 --> L1["Lambda 1<br/>registra usuario + fecha"]
    Q2 --> L2["Lambda 2<br/>genera HTML + correo"]
    L1 --> DB[("Supabase")]
    L2 --> DB
    L2 --> M["Gmail (SMTP)"]
    B --> DB
```

## Seguridad

- **API Gateway** valida el JWT de Cognito antes de dejar pasar la petición.
- **Los servicios solo aceptan tráfico del Gateway**: con `BFF_ENFORCE_SECRET_ON_ALL=true` cualquier `/api/**` (menos `/api/health`) sin el header `x-api-secret` correcto recibe `401`. El Gateway agrega ese header con *parameter mapping* en las integraciones del BFF. La comparación es en tiempo constante.
- **API key del Gateway**: `x-api-secret` es la API key compartida entre API Gateway y el BFF (los HTTP API de API Gateway no tienen API keys nativas; eso es solo de REST API). Se guarda en `API_SECRET`, nunca en el front ni en el repositorio.
- **El BFF vuelve a validar el JWT** (firma, issuer, `client_id`, `token_use=access`) y exige el grupo `ADMIN` en `/api/informes` (`403` para cualquier otro rol). La regla está en dos capas: la URL en `SecurityConfig` y `@PreAuthorize("hasRole('ADMIN')")` en cada método de `ReportController`; el botón del front es solo una comodidad, no la seguridad.
- Credenciales de Supabase y AWS solo por variables de entorno.

## Endpoints

| Método | Ruta | Protección | Respuesta |
|---|---|---|---|
| GET | `/api/health` | Pública | `200` con estado y broker |
| POST | `/api/informes` | JWT + grupo `ADMIN` + `x-api-secret` | `202` "Solicitud recibida con éxito" |
| GET | `/api/informes` | JWT + grupo `ADMIN` + `x-api-secret` | `200` lista de informes |

`/api/notice` y `/api/notificaciones` siguen en el código (fase anterior) pero ya no forman parte del flujo ni se publican en el Gateway.

Cuerpo opcional de `POST /api/informes`: `{ "email": "...", "nombre": "..." }`. El front lo envía desde el ID token porque el access token de Cognito no trae el correo. Si el token trae `email`, tiene prioridad.

## Evento

```json
{
  "eventId": "6f1c...",
  "tipo": "INFORME_SOLICITADO",
  "informeId": 7,
  "solicitanteSub": "<sub de Cognito>",
  "solicitanteNombre": "Ana Admin",
  "email": "ana@correo.cl",
  "tipoInforme": "RESUMEN_GENERAL",
  "solicitadoEn": "2026-10-14T13:00:00Z"
}
```

Ambas Lambdas son idempotentes por `eventId` y usan `ReportBatchItemFailures`: si SQS entrega un mensaje dos veces no se duplica la fila ni el correo, y si algo falla solo se reintenta ese mensaje.

## Broker intercambiable

El código solo conoce la interfaz `ReportPublisher`. `MESSAGING_PROVIDER=sns` (por defecto) publica en SNS. `MESSAGING_PROVIDER=rabbit` publica en un exchange RabbitMQ y los listeners del propio BFF hacen el trabajo; ese modo conserva el comportamiento de la fase anterior y **no envía correo**.

## Variables de entorno

Ver `.env.example`. Las credenciales del Learner Lab (`AWS_ACCESS_KEY_ID`, `AWS_SECRET_ACCESS_KEY`, `AWS_SESSION_TOKEN`) cambian en cada sesión.

## Correr y probar

```bash
cp .env.example .env
mvn test                          # pruebas Java
node lambdas/_test/run.mjs        # pruebas de las Lambdas, sin AWS
mvn spring-boot:run               # con las variables exportadas
```

En la EC2 se levanta junto a los otros servicios con `ms-goldenoddjobs-usuarios/infra/docker-compose.yml`.

## Montaje en AWS (Learner Lab)

### 1. Supabase
Ejecuta `db/schema.sql` en **SQL Editor** (crea `informe`, `registro_informe` y `notificacion`). Anota la Project URL y la **service_role key**.

### 2. SNS + 2 colas SQS
1. Topic *Standard* `informe-topic`. Su ARN va en `SNS_TOPIC_ARN`.
2. Colas *Standard* `informe-cola-1` e `informe-cola-2` (visibility timeout 60 s).
3. En **cada cola** → *SNS subscriptions* → suscribirla a `informe-topic`.

### 3. Gmail (contraseña de aplicación)
El Learner Lab no permite usar SES, así que la Lambda 2 envía por SMTP con tu Gmail. En tu cuenta de Google activa la **verificación en 2 pasos** y luego crea una **contraseña de aplicación** (myaccount.google.com → Seguridad → Contraseñas de aplicaciones). Google entrega 16 caracteres; van en `GMAIL_APP_PASSWORD`. Es una credencial: nunca en el repo.

### 4. Lambdas (en el Lab se crean desde blueprint "Process messages in Amazon SQS", Node.js 20.x, rol **LabRole**)

| Función | Cola (trigger) | Código | Variables |
|---|---|---|---|
| `informe-registrar` | `informe-cola-1` | `lambdas/lambda-1-register-request/index.mjs` | `SUPABASE_URL`, `SUPABASE_SERVICE_KEY` |
| `informe-generar` | `informe-cola-2` | `lambdas/lambda-2-generate-report/index.mjs` | `SUPABASE_URL`, `SUPABASE_SERVICE_KEY`, `GMAIL_USER`, `GMAIL_APP_PASSWORD`, `MAIL_TO` (opcional) |

Pega el código en `index.mjs` → **Deploy**. Timeout 30 s. En cada trigger activa **Report batch item failures**.

### 5. API Gateway

| Ruta | Integración | Authorizer JWT | Parameter mapping |
|---|---|---|---|
| `GET /api/health` | `http://<IP_EC2>:8083/api/health` | No | |
| `POST /api/informes` | `http://<IP_EC2>:8083/api/informes` | Sí | Overwrite header `x-api-secret` |
| `GET /api/informes` | `http://<IP_EC2>:8083/api/informes` | Sí | Overwrite header `x-api-secret` |
| `POST /api/solicitudes` | `http://<IP_EC2>:8081/api/solicitudes` | Sí | Overwrite header `x-api-secret` |
| `GET /api/solicitudes/disponibles` | `http://<IP_EC2>:8081/api/solicitudes/disponibles` | Sí | Overwrite header `x-api-secret` |
| `POST /api/solicitudes/{id}/postulaciones` | `http://<IP_EC2>:8081/api/solicitudes/{id}/postulaciones` | Sí | Overwrite header `x-api-secret` |
| `GET /api/admin/solicitudes` | `http://<IP_EC2>:8081/api/admin/solicitudes` | Sí | Overwrite header `x-api-secret` |
| `GET /api/usuarios/perfil` | `http://<IP_EC2>:8082/api/usuarios/perfil` | Sí | Overwrite header `x-api-secret` |
| `POST /api/auth/asignar-grupo` | `http://<IP_EC2>:8082/api/auth/asignar-grupo` | No (registro) | Overwrite header `x-api-secret` |

CORS: orígenes `http://localhost:5173` + dominio de Vercel; métodos `GET, POST, OPTIONS`; headers `authorization, content-type`. Abre los puertos **8081, 8082 y 8083** en el Security Group (el Gateway no tiene IP fija, no se puede filtrar por IP).

**Solo el Gateway entra.** Los tres servicios (BFF, ms-solicitudes y ms-usuarios) llevan un `ApiSecretFilter` que corre antes de la autenticación: sin el header `x-api-secret` correcto responden `401`, aunque el JWT sea válido. Todos reciben el mismo `API_SECRET` desde el `.env` de la EC2. Si se cambia el secreto, hay que actualizarlo en el `.env` **y** en el parameter mapping de cada ruta.

### 6. Verificar

```bash
API=https://<api-id>.execute-api.us-east-1.amazonaws.com
curl -i $API/api/health                                          # 200
curl -i -X POST $API/api/informes                                # 401 sin token
curl -i -X POST $API/api/informes -H "Authorization: Bearer $TOKEN_NO_ADMIN"  # 403
curl -i -X POST $API/api/informes -H "Authorization: Bearer $TOKEN_ADMIN" -H "Content-Type: application/json" -d '{}'  # 202
curl -i http://<IP_EC2>:8083/api/informes                        # 401 directo al BFF, sin secreto
curl -i http://<IP_EC2>:8081/api/admin/solicitudes -H "Authorization: Bearer $TOKEN_ADMIN"   # 401 directo a solicitudes
curl -i http://<IP_EC2>:8082/api/usuarios/perfil -H "Authorization: Bearer $TOKEN_ADMIN"     # 401 directo a usuarios
```

Evidencia: logs de ambas Lambdas en CloudWatch, mensajes en las colas, fila en `registro_informe`, informe en `GENERADO` y el correo recibido.

## Estructura

```
src/main/java/cl/goldenoddjobs/bff/
├── config/        SecurityConfig, ApiSecretFilter
├── controller/    Health, Report, Notice, Notification, ApiExceptionHandler
├── dto/           ReportEvent, ReportRequest, NoticeRequest
├── messaging/     InformePublisher (puerto) + Sns/Rabbit (adaptadores)
├── model/         Report, Notification, ReportStatus (+ ReportStatusConverter)
├── repository/
└── service/       ReportService, NoticeService, ReportGenerator
lambdas/           lambda-1-register-request, lambda-2-generate-report, _test, _obsoleto (old, can be deleted)
db/schema.sql
```
