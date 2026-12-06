# Guion de la exposición (5 min) y la demo en vivo (15 min)

## Antes de presentar (checklist)

- [ ] Los 3 integrantes con **ropa formal**.
- [ ] Abrir `https://<servicio>.onrender.com/api/healthz` **5 minutos antes**: el plan gratuito de Render se duerme y tarda unos 50 s en despertar.
- [ ] Celular o emulador con el APK que apunta a Render ya instalado y con sesión iniciada en una cuenta de demo con datos (movimientos, presupuestos, metas, familia).
- [ ] Una segunda cuenta para aceptar la invitación familiar.
- [ ] Pestañas abiertas: Swagger (`/swagger`), GitHub (Pull Requests y Actions), Neon (tablas), MongoDB Atlas (colección `actividad`), CloudAMQP (cola `finanzasmart.actividad`).
- [ ] Cronómetro visible.

## Diapositivas (máximo 5 minutos)

| # | Diapositiva | Contenido | Tiempo |
|---|---|---|---|
| 1 | **Problema** | Las familias no saben en qué se va su dinero: gastos repartidos entre personas, cuentas y tarjetas. | 0:45 |
| 2 | **Solución** | FinanzaSmart: movimientos, presupuestos con alertas, metas, finanzas en familia con roles y consejos de ahorro con IA. | 0:45 |
| 3 | **Arquitectura** | Diagrama: App Kotlin + Compose (Screaming Architecture) → API Ktor en Render (Swagger) → PostgreSQL en Neon; Gemini y Brevo como terceros; RabbitMQ → MongoDB para la bitácora; Room para modo sin conexión. | 1:15 |
| 4 | **Calidad y equipo** | Git con ramas `feature/*` y PRs, CI/CD en GitHub Actions, pruebas, traducción al inglés y uso documentado de IA. | 1:15 |
| 5 | **Resultados** | Qué aprendimos y siguientes pasos. Pasar a la demo. | 1:00 |

## Demo en vivo (máximo 15 minutos)

| Min | Quién | Qué se muestra |
|---|---|---|
| 0–2 | Integrante 1 | Registro con verificación por correo (Brevo) e inicio de sesión. |
| 2–5 | Integrante 1 | Registrar un ingreso y un gasto; ver el saldo y el filtro por tipo. |
| 5–7 | Integrante 2 | Crear un presupuesto y mostrar la alerta "Cerca del límite" o "Excedido"; notificación generada. |
| 7–9 | Integrante 2 | Crear una meta y aportar. |
| 9–11 | Integrante 3 | Familia: invitar por correo, aceptar desde la segunda cuenta, cambiar al espacio familiar y ver el resumen. |
| 11–12 | Integrante 3 | Análisis: gráfica por categoría, proyección, consejos con IA (Gemini) y exportar CSV. |
| 12–13 | Integrante 1 | **Modo sin conexión:** activar modo avión y mostrar que las listas siguen visibles (Room). Cambiar el idioma del teléfono a inglés y mostrar la app traducida. |
| 13–15 | Integrante 2 | **Swagger** en Render: `GET /api/actividad` con el token (eventos que pasaron por RabbitMQ y se guardaron en MongoDB). GitHub Actions en verde y lista de PRs. |

## Plan B

- Si Render tarda: mostrar el API local (`http://localhost:8081/swagger`) con el APK local en el emulador.
- Si Gemini agota su cuota: la app muestra consejos "Con reglas"; explicarlo como el respaldo diseñado.
- Si falla el correo: usar una cuenta ya verificada.
