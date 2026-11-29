# 1. Contexto y planteamiento del problema

## Contexto

Mucha gente tiene una idea de aplicación (una web para su negocio, una app para su club, una herramienta interna), pero no sabe programar ni a quién contratar. Al otro lado hay desarrolladores, sobre todo juniors y estudiantes, que quieren proyectos reales para ganar experiencia e ingresos y no tienen dónde encontrarlos.

Hoy esa conexión ocurre de forma informal: grupos de WhatsApp, recomendaciones o portales freelance genéricos y caros. En esos canales:

- El solicitante no sabe en qué estado va su encargo.
- El desarrollador no tiene garantía de que le paguen al entregar.
- Nadie deja registro de quién hizo qué y cuándo, así que un conflicto no tiene evidencia.

## Problema

> **¿Cómo conectar a personas que necesitan una aplicación con desarrolladores que la construyan, de forma que el trabajo avance por estados claros, el pago desbloquee la entrega y cada operación quede registrada?**

## Propuesta: Golden-Oddjobs

Golden-Oddjobs es un marketplace cloud native con tres roles:

1. El **solicitante** publica la app que necesita.
2. Un **desarrollador** toma el encargo y lo marca como entregado cuando termina.
3. El solicitante **paga** a través de una pasarela simulada, y el pago **desbloquea la descarga** de la app.
4. El **administrador** supervisa la plataforma, pide informes por correo y revisa una **auditoría** con todas las operaciones.

## Objetivos

| # | Objetivo | Cómo se cumple |
|---|---|---|
| O1 | Flujo de trabajo trazable | Estados `PUBLICADA → ACEPTADA → ENTREGADA → PAGADA` con transiciones validadas en el backend |
| O2 | Pago que libera la entrega | ms-payments publica el pago en Kafka y dos consumers independientes registran la compra y desbloquean la solicitud |
| O3 | Registro de cada operación | Todo servicio emite eventos a Kafka. El consumer `c_logs` los guarda en DynamoDB y el admin los consulta en la pantalla de Auditoría |
| O4 | Seguridad de punta a punta | Cognito (3 grupos), API Gateway con JWT, y servicios que solo aceptan tráfico del Gateway (`x-api-secret`) y vuelven a validar el token |
| O5 | Despliegue automatizado | GitHub Actions con runners self-hosted en cada EC2, y Lambdas desplegadas por pipeline |

## Fuera de alcance (MVP)

- Pagos reales. La pasarela es simulada: solo acepta tarjetas de prueba y nunca guarda el número completo.
- Chat entre solicitante y desarrollador, postulaciones con precio y pagos en cuotas. Quedaron en la fase anterior y se reemplazaron por "aceptar encargo" y un precio fijo de 50.000 CLP.
- Construir la app real. La descarga es un zip de demostración generado por el sistema.

## Contexto académico

Proyecto del ramo **Desarrollo Cloud Native I (DSY1107)** de Duoc UC, desplegado sobre **AWS Academy Learner Lab**. Las restricciones del Lab (credenciales que rotan, sin SES, Lambdas creadas desde blueprint) explican varias decisiones de la [arquitectura](06-arquitectura.md).
