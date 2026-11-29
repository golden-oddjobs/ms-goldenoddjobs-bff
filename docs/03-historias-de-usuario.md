# 3. Historias de usuario

Formato: *Como [rol], quiero [acción], para [beneficio].* Los criterios de aceptación usan Dado / Cuando / Entonces.

## Épica 1: Identidad y acceso

### HU-01 Registro con rol
**Como** visitante, **quiero** crear una cuenta eligiendo si soy solicitante o desarrollador, **para** usar la plataforma según lo que necesito.
- Dado el formulario de registro, cuando confirmo el código que llega por correo, entonces mi cuenta queda en el grupo de Cognito que elegí.
- Dado que alguien intenta registrarse como `ADMIN`, entonces el sistema lo asigna como `SOLICITANTE`.
- Se registra el evento `USER_REGISTERED` en la auditoría.

### HU-02 Inicio de sesión
**Como** usuario registrado, **quiero** iniciar sesión, **para** llegar directo al panel de mi rol.
- Dado un login correcto en Cognito, entonces soy redirigido a `/solicitante`, `/desarrollador` o `/admin` según mi grupo.
- Dado un usuario sin grupo, o que entra a un panel que no es suyo, entonces ve `/no-autorizado`.
- Dado que recargo la página, entonces sigo autenticado y mis datos cargan sin error `401`.

## Épica 2: Ciclo de vida de una solicitud

### HU-03 Publicar solicitud
**Como** solicitante, **quiero** publicar la app que necesito, **para** que un desarrollador la construya.
- Cuando envío título, descripción y tipo (móvil, web o escritorio), entonces la solicitud queda `PUBLICADA` y aparece en "Mis solicitudes".

### HU-04 Tomar un encargo
**Como** desarrollador, **quiero** ver las solicitudes disponibles y aceptar una, **para** trabajar en ella.
- Dada una solicitud `PUBLICADA`, cuando la acepto, entonces pasa a `ACEPTADA` y aparece en "Mis trabajos".
- Dado que otro desarrollador ya la aceptó, entonces recibo `409` con un mensaje claro.

### HU-05 Entregar un encargo
**Como** desarrollador, **quiero** marcar mi trabajo como entregado, **para** que el solicitante pueda pagarlo.
- Dada una solicitud `ACEPTADA` asignada a mí, cuando la marco como entregada, entonces pasa a `ENTREGADA`.
- Dada una solicitud de otro desarrollador, entonces recibo `403`.

## Épica 3: Compra y desbloqueo

### HU-06 Pagar
**Como** solicitante, **quiero** pagar una solicitud entregada, **para** desbloquear la descarga.
- Dada una solicitud `ENTREGADA`, cuando pago con `4242 4242 4242 4242`, entonces el pago queda **APROBADO** y en segundos la solicitud pasa a `PAGADA`.
- Cuando pago con `4000 0000 0000 0002`, entonces el pago queda **RECHAZADO**, la solicitud no cambia y veo el motivo.
- Dada una tarjeta inválida (Luhn, vencimiento o CVV), entonces recibo `400` y no se emite ningún evento.
- Dada una solicitud ya pagada o que no está entregada, entonces recibo `409`.

### HU-07 Mis compras
**Como** solicitante, **quiero** ver mis compras, **para** tener constancia de lo que pagué.
- La lista muestra la solicitud, el monto, la fecha y los últimos 4 dígitos de la tarjeta.

### HU-08 Descargar la app
**Como** solicitante, **quiero** descargar la app pagada, **para** recibir el producto.
- Dada una solicitud `PAGADA`, entonces descargo un zip.
- Dada una solicitud sin pagar, entonces recibo `402 Payment Required`.

## Épica 4: Administración

### HU-09 Ver toda la plataforma
**Como** admin, **quiero** ver todas las solicitudes, **para** supervisar la operación.

### HU-10 Informe por correo
**Como** admin, **quiero** pedir un informe, **para** recibir un resumen en mi correo sin esperar en la pantalla.
- Cuando pulso "Generar informe", entonces recibo `202` al instante y el informe aparece como `PENDIENTE`.
- Unos segundos después, el informe pasa a `GENERADO` y llega el correo.

### HU-11 Auditoría
**Como** admin, **quiero** ver quién hizo cada operación y cuándo, **para** resolver dudas o conflictos.
- Puedo filtrar por día, por usuario (correo) y por tipo de evento.
- Los resultados se cargan de 25 en 25 con "Cargar más".
- Un usuario que no es admin recibe `403`.
