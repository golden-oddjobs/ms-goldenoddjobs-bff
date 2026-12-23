# Golden-Oddjobs · ms-goldenoddjobs-bff (repo de la API)

**Golden-Oddjobs** es un marketplace cloud native: un solicitante publica la app que necesita, un desarrollador la construye, el solicitante paga por una pasarela simulada y el pago desbloquea la descarga. Todas las operaciones quedan auditadas.

Este repo contiene el **BFF de informes** y la **documentación del sistema completo**, con el diagrama C4 nivel 2.

> Proyecto del ramo **Desarrollo Cloud Native I (DSY1107)**, Duoc UC · AWS Academy Learner Lab.

## Documentación del sistema

| # | Documento | Contenido |
|---|---|---|
| 1 | [Contexto y problema](docs/01-contexto-y-problema.md) | Problema, propuesta, objetivos y fuera de alcance |
| 2 | [Requerimientos](docs/02-requerimientos.md) | 19 RF y 15 RNF, con cómo se cumple cada uno |
| 3 | [Historias de usuario](docs/03-historias-de-usuario.md) | 11 HU agrupadas en épicas, con criterios de aceptación |
| 4 | [Roles y alcance](docs/04-roles-y-alcance.md) | Grupos de Cognito, matriz de permisos y estados de una solicitud |
| 5 | [Flujos](docs/05-flujos.md) | Registro, login, ciclo de la solicitud, **compra**, informe, auditoría y contrato de eventos |
| 6 | [Arquitectura](docs/06-arquitectura.md) | **C1, C2**, despliegue, CI/CD, decisiones y seguridad |
| — | [AGENTS.md](AGENTS.md) | Contexto para asistentes de IA que trabajen en el repo |

## Repositorios (organización [`golden-oddjobs`](https://github.com/golden-oddjobs))

| Repo | Qué es | Dónde corre |
|---|---|---|
| [`frontend-golden-oddjobs`](https://github.com/golden-oddjobs/frontend-golden-oddjobs) | SPA React + Vite | Vercel |
| **`ms-goldenoddjobs-bff`** | Informes (SNS) + documentación del sistema | EC2 apps `:8083` |
| [`ms-goldenoddjobs-solicitudes`](https://github.com/golden-oddjobs/ms-goldenoddjobs-solicitudes) | Ciclo de vida de solicitudes y descarga | EC2 apps `:8081` |
| [`ms-goldenoddjobs-usuarios`](https://github.com/golden-oddjobs/ms-goldenoddjobs-usuarios) | Perfil y rol. Contiene el `docker-compose` de la EC2 apps | EC2 apps `:8082` |
| [`ms-goldenoddjobs-payments`](https://github.com/golden-oddjobs/ms-goldenoddjobs-payments) | Pasarela de pagos simulada, productor de `pagos` | EC2 Kafka `:8084` |
| [`golden-oddjobs-consumers`](https://github.com/golden-oddjobs/golden-oddjobs-consumers) | Kafka, Kafka UI y 3 consumers Node.js. Contiene el `docker-compose` de la EC2 Kafka | EC2 Kafka |
| [`golden-oddjobs-lambdas`](https://github.com/golden-oddjobs/golden-oddjobs-lambdas) | 6 Lambdas Node.js y el SQL de Supabase | AWS Lambda |
| [`golden-oddjobs-infra`](https://github.com/golden-oddjobs/golden-oddjobs-infra) | Infraestructura como código (OpenTofu): AWS completo y variables de Vercel | AWS y Vercel |

## C2: vista rápida

El diagrama completo, con todas las conexiones, está en [docs/06-arquitectura.md](docs/06-arquitectura.md#c2-contenedores-sistema-completo-por-proveedor-cloud).

```mermaid
flowchart LR
    subgraph VERCEL["☁️ Vercel"]
        SPA["SPA React"]
    end
    subgraph AWS["☁️ AWS"]
        COG["Cognito"]
        GW["API Gateway"]
        subgraph A["EC2 apps"]
            SOL["ms-solicitudes"]
            USR["ms-usuarios"]
            BFF["BFF"]
        end
        subgraph K["EC2 Kafka"]
            PAY["ms-payments"]
            KF[("Kafka")]
            CONS["c_logs · c_compras · c_desbloqueo"]
        end
        L["Lambdas"]
        SNS(("SNS → 2 SQS"))
        DDB[("DynamoDB")]
    end
    subgraph SUPA["☁️ Supabase"]
        PG[("PostgreSQL")]
    end
    SPA --> COG
    SPA --> GW
    GW --> SOL & USR & BFF & PAY
    GW --> L
    PAY --> KF
    SOL & USR & BFF --> KF
    KF --> CONS --> L
    L --> DDB & PG
    BFF --> SNS --> L
    SOL & PAY --> PG
```

---

## El BFF de informes

Recibe la petición del administrador, la guarda como `PENDIENTE`, la publica en **SNS** y responde `202` de inmediato. Dos colas **SQS** reparten el trabajo entre dos Lambdas: una registra quién pidió el informe y la otra lo genera y lo envía por correo. Además, cada petición se registra en la auditoría (`REPORT_REQUESTED` en Kafka).

### C3: componentes

```mermaid
flowchart TB
    GW["API Gateway"] --> F

    subgraph BFF["ms-goldenoddjobs-bff · Spring Boot 3 · Java 21"]
        F["ApiSecretFilter<br/><i>[Filtro]</i><br/>401 sin x-api-secret"]
        SEC["SecurityConfig<br/><i>[Config]</i><br/>JWT Cognito → ROLE_*"]
        RC["ReportController<br/><i>[REST]</i><br/>POST/GET /api/informes · ADMIN"]
        HC["HealthController<br/><i>[REST]</i><br/>GET /api/health"]
        EH["ApiExceptionHandler"]
        RS["ReportService<br/><i>[Servicio]</i>"]
        RG["ReportGenerator<br/><i>[Servicio]</i><br/>resumen (modo rabbit)"]
        RP["ReportPublisher<br/><i>[Puerto]</i>"]
        SNSP["SnsReportPublisher<br/><i>[Adaptador]</i>"]
        RBP["RabbitReportPublisher<br/><i>[Adaptador alternativo]</i>"]
        EP["EventPublisher<br/><i>[Puerto]</i>"]
        KEP["KafkaEventPublisher<br/><i>[Adaptador]</i>"]
        RR["ReportRepository<br/><i>[JPA]</i>"]
        DTO["DTOs: ReportRequest, ReportEvent<br/>Modelo: Report, ReportStatus"]
    end

    F --> SEC --> RC
    RC --> RS
    RS --> RR
    RS --> RP
    RS --> EP
    RS --> RG
    RP -.-> SNSP
    RP -.-> RBP
    EP -.-> KEP
    RR --> PG[("Supabase · informe")]
    SNSP --> SNS(("SNS informe-topic"))
    KEP --> KF[("Kafka · operaciones")]
```

### Endpoints

| Método | Ruta | Protección | Respuesta |
|---|---|---|---|
| GET | `/api/health` | Pública | `200` |
| POST | `/api/informes` | JWT + `ADMIN` + `x-api-secret` | `202` "Solicitud recibida con éxito" |
| GET | `/api/informes` | JWT + `ADMIN` + `x-api-secret` | `200` lista de informes |

`/api/notice` y `/api/notificaciones` siguen en el código desde la fase anterior, pero ya no se publican en el Gateway.

### Variables de entorno

Ver `.env.example`. Las principales:
- `SUPABASE_DB_URL`, `SUPABASE_DB_USER`, `SUPABASE_DB_PASSWORD`.
- `COGNITO_USER_POOL_ID`, `COGNITO_APP_CLIENT_ID`.
- `API_SECRET`.
- `SNS_TOPIC_ARN` y `MESSAGING_PROVIDER` (`sns` o `rabbit`).
- `KAFKA_BOOTSTRAP_SERVERS` y `EVENTS_ENABLED`.

### Probar y desplegar

```bash
mvn clean test        # pruebas unitarias (también corren en GitHub Actions)
```

Cada push a `main` ejecuta `.github/workflows/ci-cd.yml`:
1. **test** (`ubuntu-latest`): corre `mvn -B clean test`.
2. **deploy** (runner self-hosted `apps`): hace `git pull` en la EC2, ejecuta `docker-compose up -d --build --force-recreate --no-deps ms-goldenoddjobs-bff` y espera el log `Started BffApplication`.

Las Lambdas de informes (`informe-registrar` e `informe-generar`) se mantienen en [`golden-oddjobs-lambdas`](https://github.com/golden-oddjobs/golden-oddjobs-lambdas).

### Rutas de API Gateway (todas)

Todas usan el authorizer `cognito-jwt` y el parameter mapping `header.x-api-secret` (*Overwrite*), salvo las excepciones indicadas.

| Ruta | Integración |
|---|---|
| `GET /api/health` | `http://<EC2_APPS>:8083/api/health` (sin JWT) |
| `POST`, `GET /api/informes` | `http://<EC2_APPS>:8083/api/informes` |
| `POST /api/solicitudes` | `http://<EC2_APPS>:8081/api/solicitudes` |
| `GET /api/solicitudes/mias` · `/disponibles` · `/asignadas` | `http://<EC2_APPS>:8081/api/solicitudes/...` |
| `GET /api/solicitudes/{id}` · `/{id}/descarga` | `http://<EC2_APPS>:8081/api/solicitudes/{id}...` |
| `POST /api/solicitudes/{id}/aceptar` · `/{id}/entregar` | `http://<EC2_APPS>:8081/api/solicitudes/{id}/...` |
| `GET /api/admin/solicitudes` | `http://<EC2_APPS>:8081/api/admin/solicitudes` |
| `GET /api/usuarios/perfil` | `http://<EC2_APPS>:8082/api/usuarios/perfil` |
| `POST /api/auth/asignar-grupo` | `http://<EC2_APPS>:8082/api/auth/asignar-grupo` (sin JWT: se usa al registrarse) |
| `POST /api/pagos` · `GET /api/pagos/mis-compras` | `http://<EC2_KAFKA>:8084/api/pagos...` |
| `GET /api/audit` | Lambda `golden-audit-reader`, payload 2.0 (sin `x-api-secret`) |

CORS: orígenes `http://localhost:5173` y el dominio de Vercel; métodos `GET, POST, OPTIONS`; headers `authorization, content-type`.

### Montaje de informes en AWS

1. **Supabase:** ejecuta `db/schema.sql` en el SQL Editor.
2. **SNS + SQS:**
   - Crea el topic Standard `informe-topic`.
   - Crea las colas `informe-cola-1` e `informe-cola-2` (visibility timeout 60 s) y suscribe cada una al topic.
3. **Gmail:** activa la verificación en 2 pasos y crea una contraseña de aplicación. Va en `GMAIL_APP_PASSWORD` de la Lambda, nunca en el repo.
4. **Lambdas:** créalas desde el blueprint "Process messages in Amazon SQS" con el rol **LabRole**. Cada una con su cola como trigger y **Report batch item failures** activado.
   - Después de un reinicio del Lab, revisa que los triggers sigan *Enabled*.

### Verificar que nada se salta el Gateway

```bash
curl -i $API/api/informes                                     # 401 sin token (Gateway)
curl -i $API/api/informes -H "Authorization: Bearer $NO_ADMIN" # 403 (BFF)
curl -i http://<EC2_APPS>:8083/api/informes                   # 401 directo a la EC2, sin x-api-secret
```
