# 6. Arquitectura

Diagramas en notación **C4** (Simon Brown). C1 y C2 están en este repo porque `ms-goldenoddjobs-bff` es el repo de la API. Cada repo tiene su propio **C3** en su README.

## C1: Contexto del sistema

```mermaid
flowchart TB
    S["👤 Solicitante<br/><i>[Persona]</i><br/>Publica apps, paga y descarga"]
    D["👤 Desarrollador<br/><i>[Persona]</i><br/>Toma encargos y los entrega"]
    A["👤 Administrador<br/><i>[Persona]</i><br/>Supervisa, pide informes y audita"]
    GO["🟦 Golden-Oddjobs<br/><i>[Sistema de software]</i><br/>Marketplace de desarrollo de apps"]
    COG["Amazon Cognito<br/><i>[Sistema externo]</i><br/>Identidad y grupos"]
    MAIL["Gmail<br/><i>[Sistema externo]</i><br/>Envío de informes"]
    S --> GO
    D --> GO
    A --> GO
    GO -- "Autentica usuarios" --> COG
    GO -- "Envía informes (SMTP)" --> MAIL
    MAIL -. "Correo" .-> A
```

## C2: Contenedores (sistema completo por proveedor cloud)

```mermaid
flowchart TB
    USER["👤 Usuarios<br/>Solicitante · Desarrollador · Admin"]

    subgraph VERCEL["☁️ Vercel"]
        SPA["SPA Golden-Oddjobs<br/><i>[Contenedor: React 18 + Vite]</i><br/>UI por rol, login OIDC + PKCE"]
    end

    subgraph AWS["☁️ AWS · us-east-1 · Learner Lab"]
        COG["Amazon Cognito<br/><i>[User Pool]</i><br/>Grupos ADMIN · SOLICITANTE · DESARROLLADOR"]
        GW["API Gateway<br/><i>[HTTP API]</i><br/>CORS · JWT authorizer · inyecta x-api-secret"]

        subgraph EC2A["EC2 apps · t2.small · Docker Compose"]
            SOL["ms-solicitudes<br/><i>[Spring Boot 3 · :8081]</i><br/>Ciclo de vida de solicitudes"]
            USR["ms-usuarios<br/><i>[Spring Boot 3 · :8082]</i><br/>Perfil y asignación de rol"]
            BFF["BFF<br/><i>[Spring Boot 3 · :8083]</i><br/>Informes"]
        end

        subgraph EC2K["EC2 golden-kafka · t3.small · Docker Compose"]
            PAY["ms-payments<br/><i>[Spring Boot 3 · :8084]</i><br/>Pasarela simulada"]
            KAFKA[("Apache Kafka 3.8<br/><i>[KRaft · 1 broker]</i><br/>topics: pagos · operaciones")]
            KUI["Kafka UI<br/><i>[:8080, login]</i>"]
            CL["c_logs<br/><i>[Node.js · group logs]</i>"]
            CC["c_compras<br/><i>[Node.js · group compras]</i>"]
            CD["c_desbloqueo<br/><i>[Node.js · group desbloqueo]</i>"]
        end

        LW["λ golden-log-writer<br/><i>[Node.js 22]</i>"]
        LP["λ golden-purchases<br/><i>[Node.js 22]</i>"]
        LU["λ golden-unlock<br/><i>[Node.js 22]</i>"]
        LA["λ golden-audit-reader<br/><i>[Node.js 22]</i>"]

        SNS(("SNS<br/>informe-topic"))
        Q1["SQS informe-cola-1"]
        Q2["SQS informe-cola-2"]
        LR["λ informe-registrar<br/><i>escribe en BD</i>"]
        LG["λ informe-generar<br/><i>escribe en BD + correo</i>"]

        DDB[("DynamoDB<br/><i>[NoSQL]</i><br/>OperationLog · Perfil")]
    end

    subgraph SUPA["☁️ Supabase"]
        PG[("PostgreSQL<br/><i>[SQL]</i><br/>solicitud · compra · informe · registro_informe")]
    end

    subgraph GOOGLE["☁️ Google"]
        GM["Gmail SMTP"]
    end

    USER -- "HTTPS" --> SPA
    SPA -- "OIDC / PKCE" --> COG
    SPA -- "HTTPS + Bearer JWT" --> GW
    COG -. "JWKS" .-> GW

    GW -- "x-api-secret" --> SOL
    GW -- "x-api-secret" --> USR
    GW -- "x-api-secret" --> BFF
    GW -- "x-api-secret" --> PAY
    GW -- "Lambda proxy 2.0" --> LA

    PAY -- "REST (IP privada)" --> SOL
    PAY -- "PAYMENT_*" --> KAFKA
    SOL -- "REQUEST_*" --> KAFKA
    USR -- "USER_REGISTERED" --> KAFKA
    BFF -- "REPORT_REQUESTED" --> KAFKA
    KUI --- KAFKA

    KAFKA --> CL
    KAFKA --> CC
    KAFKA --> CD
    CL -- "Invoke" --> LW
    CC -- "Invoke" --> LP
    CD -- "Invoke" --> LU

    LW --> DDB
    LA --> DDB
    USR --> DDB
    LP --> PG
    LU --> PG
    SOL --> PG
    PAY --> PG

    BFF --> PG
    BFF -- "Publish" --> SNS
    SNS --> Q1
    SNS --> Q2
    Q1 --> LR
    Q2 --> LG
    LR --> PG
    LG --> PG
    LG --> GM
    USR -- "AdminAddUserToGroup" --> COG
```

## Despliegue

| Pieza | Dónde corre | Cómo se despliega |
|---|---|---|
| SPA | Vercel (Hobby) | Push a `main` → build automático de Vercel. `ci.yml` compila como verificación |
| ms-solicitudes, ms-usuarios, BFF | EC2 apps (`10.0.0.35`, Elastic IP) | GitHub Actions: `test` en `ubuntu-latest` → `deploy` en el runner self-hosted `apps` (`git pull` + `docker-compose up -d --build --force-recreate --no-deps`) |
| Kafka, Kafka UI, consumers, ms-payments | EC2 golden-kafka (`10.0.0.222`, Elastic IP) | GitHub Actions → runner self-hosted `kafka` |
| 6 Lambdas | AWS Lambda | GitHub Actions → runner `kafka` → `aws lambda update-function-code`, con las credenciales del rol de la instancia (LabRole) |
| VPC, EC2, DynamoDB, SNS/SQS, Lambdas, Cognito, API Gateway, CloudWatch y variables de Vercel | AWS y Vercel | Infraestructura como código con OpenTofu en [`golden-oddjobs-infra`](https://github.com/golden-oddjobs/golden-oddjobs-infra): `scripts/up.sh` recrea todo después de un reset del lab |
| Supabase | Servicio gestionado, fuera del lab | Schema con los SQL de este repo y de `golden-oddjobs-lambdas`. También guarda el state cifrado de OpenTofu |

```mermaid
flowchart LR
    DEV["git push a main"] --> GH["GitHub · org golden-oddjobs"]
    GH --> T["Job test<br/>ubuntu-latest<br/>mvn test / npm test"]
    T -->|verde| R1["Runner apps<br/>(EC2 apps)"]
    T -->|verde| R2["Runner kafka<br/>(EC2 golden-kafka)"]
    R1 --> C1["docker-compose up --build<br/>espera 'Started ...Application'"]
    R2 --> C2["docker compose up --build<br/>espera 'listening on'"]
    R2 --> C3["aws lambda update-function-code"]
    GH --> V["Vercel (front)"]
```

**Infraestructura como código:** todo lo de AWS (red, EC2 con su bootstrap, Cognito, API Gateway, mensajería, DynamoDB, alarmas y dashboard de CloudWatch) y las variables del front en Vercel están en [`golden-oddjobs-infra`](https://github.com/golden-oddjobs/golden-oddjobs-infra). Cada EC2 nueva instala Docker, clona sus repos, lee su `.env` desde SSM, levanta el stack y registra su runner sola.

**Por qué runners self-hosted y no SSH desde GitHub:** el Learner Lab rota las credenciales de AWS en cada sesión. El runner dentro de la EC2 usa el rol de la instancia, así que no hay que guardar credenciales temporales ni el `.pem` en GitHub, y tampoco abrir SSH para los deploys. Los runners están registrados en la **organización**, así que un solo runner por EC2 atiende a todos los repos que despliegan ahí.

## Correspondencia con el diagrama de referencia del ramo

| Diagrama de referencia | Golden-Oddjobs |
|---|---|
| Vercel SPA (React) | `frontend-golden-oddjobs` en Vercel (React + Vite) |
| API Gateway ↔ Cognito | HTTP API con JWT authorizer `cognito-jwt`, CORS y `x-api-secret` como token hacia la integración |
| API REST Spring Boot en EC2 | ms-solicitudes, ms-usuarios y BFF en la EC2 apps, más ms-payments en la EC2 Kafka |
| Kafka KRaft, 1 broker, topic `pagos` | Kafka 3.8.1 KRaft, topics `pagos` y `operaciones` (2 particiones cada uno) |
| Kafka UI | `provectuslabs/kafka-ui` con login |
| c_01 inventario → lambda_inventario | `c_compras` (group `compras`) → `golden-purchases` → Supabase `compra` |
| c_02 registro → lambda_registro (DynamoDB) | `c_logs` (group `logs`) → `golden-log-writer` → DynamoDB `OperationLog` |
| c_03 procesar → lambda_procesar | `c_desbloqueo` (group `desbloqueo`) → `golden-unlock` → Supabase `solicitud` = PAGADA |
| DB_APP (Supabase) | Supabase PostgreSQL |
| SNS → sqs-db / sqs-email | `informe-topic` → `informe-cola-1` / `informe-cola-2` |
| lambda_db_informe / lambda_email_informe | `informe-registrar` (BD) / `informe-generar` (BD + correo) |
| Email service | Gmail SMTP (el Lab no permite SES) |

## Decisiones de arquitectura

| # | Decisión | Alternativa descartada | Motivo |
|---|---|---|---|
| D1 | Kafka en una EC2 propia | Kafka en la EC2 apps | La t2.small de apps no tiene RAM para Kafka. Separarlos también aísla fallas |
| D2 | KRaft | ZooKeeper | Un proceso menos, menos memoria, y es el modo recomendado desde Kafka 3.x |
| D3 | ms-payments como microservicio aparte | Endpoint dentro de ms-solicitudes | Responsabilidad única, como una pasarela real. Puede fallar o escalar sin tocar solicitudes |
| D4 | Consumers en Node.js que invocan Lambdas | Lógica dentro del consumer | Lo pide la referencia. Además las Lambdas son pequeñas, testeables y se despliegan por separado |
| D5 | Dos topics (`pagos`, `operaciones`) | Un solo topic | Los consumers de pago solo leen pagos. La auditoría lee los dos |
| D6 | Auditoría con Lambda detrás del Gateway | Endpoint en el BFF | DynamoDB queda leído y escrito solo por Lambdas, y la consulta escala sin carga en la EC2 |
| D7 | Diseño de DynamoDB PK `day` + SK `timestamp#eventId` + GSI `actor-index` | Scan con filtros | Las consultas por día y por usuario son `Query`, sin `Scan` |
| D8 | Idempotencia por `eventId` en cada escritura | Exactly-once de Kafka | Más simple, y funciona también ante reintentos del consumer o de SQS |
| D9 | Supabase pooler en modo transacción (`:6543`, `prepareThreshold=0`) para ms-payments | Modo sesión (`:5432`) | El modo sesión permite solo 15 clientes entre todos los servicios |
| D10 | Refrescos programados en la UI | Polling constante | Menos carga y menos costo, con la misma sensación de tiempo real |
| D11 | Infraestructura como código (OpenTofu) | Montaje manual desde la consola | Un reset del Learner Lab borra todo; con IaC el entorno se recrea con un comando. Detalle en el [ADR 0001](https://github.com/golden-oddjobs/golden-oddjobs-infra/blob/main/docs/adr/0001-infraestructura-como-codigo.md) |
| D12 | Configuración en SSM y rol de instancia en ambas EC2 | `.env` escrito a mano con claves temporales | Las claves del lab rotan en cada sesión y no deben vivir en disco |

## Seguridad en capas

1. **Cognito:** el usuario se autentica con Authorization Code + PKCE, sin secretos en el front.
2. **API Gateway:** el JWT authorizer rechaza tokens inválidos o vencidos con `401` antes de llegar al backend. CORS limitado al dominio de Vercel y a localhost.
3. **Token hacia la integración:** el Gateway agrega `x-api-secret` (parameter mapping *Overwrite*). Cada servicio lo compara en tiempo constante, y si falta responde `401`. Así nadie puede saltarse el Gateway apuntando directo a la IP de la EC2.
4. **Servicio:** revalida el JWT (firma, issuer, `client_id`, `token_use=access`) y exige el rol con `@PreAuthorize`.
5. **Red:** el puerto 9092 de Kafka solo es accesible desde el Security Group de la EC2 apps. Kafka UI solo desde la IP del dueño, y con login.
6. **Datos:** tarjeta enmascarada (solo los últimos 4 dígitos). Secretos solo en variables de entorno.
