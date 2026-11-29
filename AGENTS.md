# AGENTS.md · ms-goldenoddjobs-bff

Contexto para asistentes de IA (Claude, Copilot, Cursor, etc.) que trabajen en este repositorio.

## Sistema (resumen para la IA)

Golden-Oddjobs es un marketplace: un **solicitante** publica una app, un **desarrollador** la acepta y la entrega, el solicitante **paga** (pasarela simulada, 50.000 CLP fijos) y el pago **desbloquea la descarga**. El **admin** pide informes por correo y revisa la auditoría.

- Estados de una solicitud: `PUBLICADA → ACEPTADA → ENTREGADA → PAGADA`.
- Identidad: Cognito con 3 grupos (`ADMIN`, `SOLICITANTE`, `DESARROLLADOR`), leídos del claim `cognito:groups`.
- Entrada única: API Gateway (HTTP API) con JWT authorizer. A las integraciones HTTP les inyecta `x-api-secret`, y todo servicio responde `401` sin ese header.
- Eventos: Kafka 3.8 KRaft con los topics `pagos` (ms-payments) y `operaciones` (el resto). Todos usan el contrato `{eventId, type, occurredAt, actor{sub,email,role}, entity{type,id}, data}`.
- Consumers: `c_logs` (group `logs`) → λ golden-log-writer → DynamoDB `OperationLog`; `c_compras` (group `compras`) → λ golden-purchases → Supabase `compra`; `c_desbloqueo` (group `desbloqueo`) → λ golden-unlock → Supabase `solicitud`.
- Informes: BFF → SNS `informe-topic` → 2 SQS → λ informe-registrar (BD) y λ informe-generar (BD + Gmail).
- Bases de datos: Supabase PostgreSQL (SQL) y DynamoDB (NoSQL).
- Infraestructura: EC2 apps (`10.0.0.35`: solicitudes :8081, usuarios :8082, bff :8083) y EC2 golden-kafka (`10.0.0.222`: Kafka, Kafka UI :8080, consumers, ms-payments :8084), ambas en AWS Learner Lab. Front en Vercel.
- Documentación completa: `ms-goldenoddjobs-bff/docs/` (contexto, RF/RNF, HU, roles, flujos, C1/C2).

## Reglas para trabajar en este repo

- La documentación y los mensajes al usuario van en **español**. El código y los commits, en inglés. Los nombres de campos JSON de la API se mantienen en español (`titulo`, `estado`, `solicitudId`...).
- Nunca escribas secretos en el repo (contraseñas de Supabase, `API_SECRET`, service_role key, contraseña de aplicación de Gmail). Van en `.env` o en variables de la Lambda.
- Toda escritura disparada por un evento debe ser **idempotente por `eventId`**.
- Las transiciones de estado se hacen con updates condicionales (`WHERE estado = <anterior>`) y responden `409` si no aplican.
- Antes de proponer un cambio, corre las pruebas del repo. El pipeline no despliega si fallan.
- Restricciones del Learner Lab: las credenciales rotan en cada sesión, no hay SES, las Lambdas se crean desde blueprint con `LabRole` y los triggers de SQS se desactivan al reiniciar el Lab.

## Este repo

- Spring Boot 3.3 + Java 21. Paquete `cl.goldenoddjobs.bff`.
- Responsabilidad: informes (`POST/GET /api/informes`, solo ADMIN). Publica en SNS vía el puerto `ReportPublisher` y emite `REPORT_REQUESTED` vía `EventPublisher`.
- Este repo es el **repo de la API**: aquí viven los documentos del sistema (`docs/`) y el C2. Si cambia la arquitectura, actualiza `docs/06-arquitectura.md`.
- Pruebas: `mvn clean test`. Deploy: `.github/workflows/ci-cd.yml`, runner `apps`.
