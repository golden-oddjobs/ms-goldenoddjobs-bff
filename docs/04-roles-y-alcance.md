# 4. Roles y alcance

## Roles (grupos de Cognito)

| Rol | Grupo Cognito | Cómo se obtiene | Panel |
|---|---|---|---|
| Solicitante | `SOLICITANTE` | Autorregistro | `/solicitante` |
| Desarrollador | `DESARROLLADOR` | Autorregistro | `/desarrollador` |
| Administrador | `ADMIN` | Solo a mano en la consola de Cognito | `/admin` |

El grupo viaja en el claim `cognito:groups` del access token. Cada servicio lo convierte en `ROLE_<GRUPO>` y protege sus métodos con `@PreAuthorize`. Los botones del front son solo una comodidad: la seguridad real está en el backend.

## Matriz de permisos

| Operación | Endpoint | Solicitante | Desarrollador | Admin |
|---|---|:-:|:-:|:-:|
| Ver perfil | `GET /api/usuarios/perfil` | ✅ | ✅ | ✅ |
| Publicar solicitud | `POST /api/solicitudes` | ✅ | | |
| Mis solicitudes | `GET /api/solicitudes/mias` | ✅ | | |
| Detalle de solicitud propia | `GET /api/solicitudes/{id}` | ✅ | | |
| Descargar app pagada | `GET /api/solicitudes/{id}/descarga` | ✅ | | |
| Pagar | `POST /api/pagos` | ✅ | | |
| Mis compras | `GET /api/pagos/mis-compras` | ✅ | | |
| Solicitudes disponibles | `GET /api/solicitudes/disponibles` | | ✅ | |
| Aceptar solicitud | `POST /api/solicitudes/{id}/aceptar` | | ✅ | |
| Mis trabajos | `GET /api/solicitudes/asignadas` | | ✅ | |
| Entregar | `POST /api/solicitudes/{id}/entregar` | | ✅ | |
| Todas las solicitudes | `GET /api/admin/solicitudes` | | | ✅ |
| Pedir informe / ver informes | `POST` / `GET /api/informes` | | | ✅ |
| Auditoría | `GET /api/audit` | | | ✅ |

## Estados de una solicitud

```mermaid
stateDiagram-v2
    [*] --> PUBLICADA: Solicitante publica
    PUBLICADA --> ACEPTADA: Desarrollador acepta
    ACEPTADA --> ENTREGADA: Desarrollador marca entregada
    ENTREGADA --> PAGADA: Pago aprobado (Kafka → c_desbloqueo → golden-unlock)
    ENTREGADA --> ENTREGADA: Pago rechazado
    PAGADA --> [*]: Descarga disponible
```

Cada transición es un `UPDATE ... WHERE estado = <anterior>` condicional. Si dos personas actúan a la vez, solo una gana y la otra recibe `409`.

## Alcance del MVP

**Incluido**
- Registro, login y logout con Cognito y 3 grupos.
- Ciclo completo: publicar, aceptar, entregar, pagar, desbloquear y descargar.
- Pasarela de pagos simulada con tarjetas de prueba y precio fijo de 50.000 CLP.
- Informes asíncronos por correo (SNS + 2 SQS + 2 Lambdas).
- Auditoría de todas las operaciones (Kafka → DynamoDB) con pantalla de consulta para el admin.
- CI/CD en todos los repos.

**Excluido**
- Pagos reales, reembolsos y disputas.
- Chat, postulaciones con precio y pagos en cuotas.
- Subida de archivos reales por parte del desarrollador (la descarga es un zip de demostración).
- Modo local completo con docker-compose (planificado para después de la evaluación).
