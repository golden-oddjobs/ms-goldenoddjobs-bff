# 5. Flujos

Todos los flujos entran por **API Gateway**. El front (Vercel) nunca llama directo a una EC2 ni a una Lambda.

## 5.1 Registro

```mermaid
sequenceDiagram
    autonumber
    actor U as Visitante
    participant SPA as SPA (Vercel)
    participant COG as Cognito
    participant GW as API Gateway
    participant USR as ms-usuarios (EC2 apps)
    participant K as Kafka (operaciones)

    U->>SPA: Formulario de registro + rol
    SPA->>COG: SignUp (amazon-cognito-identity-js)
    COG-->>U: Código por correo
    U->>SPA: Ingresa el código
    SPA->>COG: ConfirmSignUp
    SPA->>GW: POST /api/auth/asignar-grupo {email, rol}
    GW->>USR: + header x-api-secret
    USR->>USR: Rol ≠ SOLICITANTE/DESARROLLADOR → SOLICITANTE
    USR->>COG: AdminAddUserToGroup
    USR-)K: USER_REGISTERED
    USR-->>SPA: 200
```

## 5.2 Inicio de sesión (Authorization Code + PKCE)

```mermaid
sequenceDiagram
    autonumber
    actor U as Usuario
    participant SPA as SPA (Vercel)
    participant COG as Cognito Hosted UI
    participant GW as API Gateway
    participant MS as Microservicio (EC2)

    U->>SPA: "Iniciar sesión"
    SPA->>COG: /authorize (code_challenge)
    U->>COG: Correo + contraseña
    COG-->>SPA: /callback?code=...
    SPA->>COG: /token (code + code_verifier)
    COG-->>SPA: id_token + access_token (cognito:groups)
    SPA->>SPA: Guarda la sesión en sessionStorage y redirige según el grupo
    SPA->>GW: GET /api/... Authorization: Bearer access_token
    GW->>GW: JWT authorizer (firma, issuer, audience)
    GW->>MS: + header x-api-secret
    MS->>MS: ApiSecretFilter → revalida el JWT → @PreAuthorize(rol)
    MS-->>SPA: 200 / 403
```

`apiClient.js` lee el token desde `sessionStorage` en **cada** petición. Así, al recargar la página no hay peticiones que salgan sin token.

## 5.3 Publicar, aceptar y entregar

```mermaid
sequenceDiagram
    autonumber
    actor S as Solicitante
    actor D as Desarrollador
    participant GW as API Gateway
    participant SOL as ms-solicitudes
    participant DB as Supabase (solicitud)
    participant K as Kafka (operaciones)

    S->>GW: POST /api/solicitudes
    GW->>SOL: + x-api-secret
    SOL->>DB: INSERT estado=PUBLICADA
    SOL-)K: REQUEST_CREATED
    D->>GW: GET /api/solicitudes/disponibles
    D->>GW: POST /api/solicitudes/{id}/aceptar
    GW->>SOL: + x-api-secret
    SOL->>DB: UPDATE ... SET ACEPTADA WHERE estado=PUBLICADA
    alt 0 filas actualizadas
        SOL-->>D: 409 Ya fue aceptada
    else 1 fila
        SOL-)K: REQUEST_ACCEPTED
        SOL-->>D: 200
    end
    D->>GW: POST /api/solicitudes/{id}/entregar
    SOL->>DB: UPDATE ... SET ENTREGADA WHERE estado=ACEPTADA AND desarrollador=yo
    SOL-)K: REQUEST_DELIVERED
```

## 5.4 Compra (flujo principal de la evaluación)

```mermaid
sequenceDiagram
    autonumber
    actor S as Solicitante
    participant SPA as SPA
    participant GW as API Gateway
    participant PAY as ms-payments (EC2 kafka)
    participant SOL as ms-solicitudes (EC2 apps)
    participant K as Kafka topic "pagos"
    participant CC as c_compras (group compras)
    participant CD as c_desbloqueo (group desbloqueo)
    participant CL as c_logs (group logs)
    participant LP as λ golden-purchases
    participant LU as λ golden-unlock
    participant LW as λ golden-log-writer
    participant DB as Supabase
    participant DY as DynamoDB OperationLog

    S->>SPA: "Pagar y desbloquear" (tarjeta)
    SPA->>GW: POST /api/pagos
    GW->>PAY: + x-api-secret
    PAY->>PAY: CardValidator (Luhn, vencimiento, CVV) → 400 si es inválida
    PAY->>SOL: GET /api/solicitudes/{id} (token del usuario + x-api-secret, IP privada)
    SOL-->>PAY: estado, dueño
    PAY->>PAY: ¿Es el dueño? ¿ENTREGADA? ¿No pagada? → 404/409
    PAY->>K: PAYMENT_APPROVED o PAYMENT_REJECTED (acks=all, key=solicitudId)
    K-->>PAY: ack (si no confirma → 503)
    PAY-->>SPA: 200 {estado, pagoId, ultimos4}
    par Grupos independientes
        K->>CC: evento
        CC->>CC: ¿APPROVED? si no, lo ignora
        CC->>LP: Invoke (síncrono, 3 reintentos)
        LP->>DB: INSERT compra ON CONFLICT event_id
    and
        K->>CD: evento
        CD->>LU: Invoke
        LU->>DB: UPDATE solicitud SET PAGADA WHERE estado=ENTREGADA
    and
        K->>CL: evento
        CL->>LW: Invoke
        LW->>DY: PutItem (attribute_not_exists)
    end
    SPA->>GW: Refrescos a los 3 s, 8 s y 15 s
    SPA-->>S: Estado PAGADA + "Descargar app" + fila en "Mis compras"
```

**Por qué dos consumers procesan el mismo pago:** cada uno hace una parte distinta (registrar la compra o desbloquear la solicitud) con su propio consumer group. Kafka entrega el evento a los dos grupos por separado. Si uno falla o se atrasa, el otro sigue, y cada grupo retoma desde su propio offset.

## 5.5 Informe por correo (SNS + SQS)

```mermaid
sequenceDiagram
    autonumber
    actor A as Admin
    participant GW as API Gateway
    participant BFF as BFF (EC2 apps)
    participant DB as Supabase
    participant SNS as SNS informe-topic
    participant Q1 as SQS cola-1
    participant Q2 as SQS cola-2
    participant L1 as λ informe-registrar
    participant L2 as λ informe-generar
    participant M as Gmail SMTP
    participant K as Kafka (operaciones)

    A->>GW: POST /api/informes
    GW->>BFF: + x-api-secret
    BFF->>DB: INSERT informe PENDIENTE
    BFF->>SNS: Publish INFORME_SOLICITADO
    BFF-)K: REPORT_REQUESTED
    BFF-->>A: 202 Solicitud recibida con éxito
    SNS->>Q1: copia
    SNS->>Q2: copia
    Q1->>L1: lote
    L1->>DB: INSERT registro_informe (quién y cuándo)
    Q2->>L2: lote
    L2->>DB: Lee datos y marca el informe GENERADO
    L2->>M: Envía el informe HTML
```

## 5.6 Auditoría

```mermaid
sequenceDiagram
    autonumber
    actor A as Admin
    participant SPA as SPA
    participant GW as API Gateway
    participant LA as λ golden-audit-reader
    participant DY as DynamoDB OperationLog

    A->>SPA: Pantalla Auditoría (día, usuario, tipo)
    SPA->>GW: GET /api/audit?day=&actor=&type=&limit=25&cursor=
    GW->>GW: JWT authorizer
    GW->>LA: Payload 2.0 con los claims
    LA->>LA: ¿cognito:groups contiene ADMIN? si no → 403
    alt con actor
        LA->>DY: Query actor-index (actor, sk empieza con el día)
    else sin actor
        LA->>DY: Query PK day
    end
    LA-->>SPA: items + nextCursor (base64url)
    SPA-->>A: Tabla + "Cargar más"
```

## Tipos de evento

| Evento | Productor | Topic |
|---|---|---|
| `USER_REGISTERED` | ms-usuarios | `operaciones` |
| `REQUEST_CREATED`, `REQUEST_ACCEPTED`, `REQUEST_DELIVERED`, `REQUEST_DOWNLOADED` | ms-solicitudes | `operaciones` |
| `REPORT_REQUESTED` | BFF | `operaciones` |
| `PAYMENT_APPROVED`, `PAYMENT_REJECTED` | ms-payments | `pagos` |

Todos comparten el mismo contrato:

```json
{
  "eventId": "uuid",
  "type": "PAYMENT_APPROVED",
  "occurredAt": "2026-11-29T05:30:00Z",
  "actor": { "sub": "...", "email": "ana@correo.cl", "role": "SOLICITANTE" },
  "entity": { "type": "request", "id": "42" },
  "data": { "paymentId": "...", "requestId": 42, "requestTitle": "App para mi club", "amount": 50000,
            "currency": "CLP", "cardLast4": "4242", "requesterSub": "...", "requesterEmail": "ana@correo.cl" }
}
```
