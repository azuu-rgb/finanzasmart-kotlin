# Uso de IA en el desarrollo (Vibecoding)

Este documento describe **cómo** usamos asistentes de IA en FinanzaSmart: herramientas, metodología, prompts reales y los controles que aplicamos antes de integrar cualquier cambio.

## Herramientas

| Herramienta | Para qué la usamos |
|---|---|
| **Claude Code** (extensión de VS Code, modo agente) | Analizar la rúbrica, planear funcionalidades, generar código en varias capas, ejecutar compilaciones y pruebas, y preparar ramas y commits |
| **Google Gemini** (dentro del producto) | Generar los consejos de ahorro personalizados que ve el usuario (`backend/.../consejos/services/GeminiCliente.kt`) |

## Metodología

La IA no se usó como autocompletado sino con un flujo de trabajo fijo:

1. **Contexto primero.** Cada sesión empieza pidiendo al asistente que lea la estructura del repositorio y los archivos de la capa que se va a tocar (por ejemplo los `repositories/` de la app) antes de proponer cambios.
2. **Plan antes de código.** Se pide un plan con ramas, archivos afectados y riesgos. El equipo lo revisa y ajusta (por ejemplo: "sin cambiar el comportamiento actual de la app").
3. **Restricciones explícitas en el prompt.** Arquitectura (Screaming Architecture: `entities → repositories → services → viewmodels/controllers → ui`), estilo del código existente, idioma de los nombres (español) y que toda integración externa sea opcional por variables de entorno.
4. **Una rama por funcionalidad.** Cada cambio se hace en su `feature/...` y llega a `main` por Pull Request revisado por otro integrante.
5. **Verificación automática.** El asistente compila (`./gradlew assembleDebug`, `./gradlew test`) y corre las pruebas antes de cada commit. Si algo falla, se corrige y se vuelve a ejecutar; no se hace commit de código que no compila.
6. **Revisión humana.** Un integrante lee el diff completo, prueba en emulador o celular y aprueba el PR. La IA nunca hace merge.

## Prompts representativos

Los prompts se escribieron en español. Se resumen los más importantes y lo que produjeron.

### 1. Análisis de la rúbrica

> Analiza el PDF de la rúbrica, revisa cuáles son los puntos que tenemos, genera una tabla con cada punto y un total.

**Resultado:** tabla criterio por criterio con evidencia del repositorio (rutas de archivos, historial de Git) y lista de lo que faltaba para el 100.

### 2. Plan de implementación con restricciones

> Realiza un plan para realizar cada una de las implementaciones sin cambiar la aplicación como está; realiza las adiciones necesarias para que podamos tener un 100; usa branches y commits.

**Resultado:** cinco ramas independientes que salen de `main`:

| Rama | Contenido |
|---|---|
| `feature/ci-cd` | GitHub Actions para la app (pruebas + APK + Release) y para el API (pruebas + JAR + Docker + despliegue en Render) |
| `feature/room-cache` | Room como caché local con la estrategia "red primero, caché como respaldo" |
| `feature/eventos-actividad` | Bitácora de actividad: RabbitMQ (cola) → consumidor → MongoDB (NoSQL) |
| `feature/traducciones` | Textos en `strings.xml` y traducción al inglés en `values-en/` |
| `docs/uso-ia-y-exposicion` | Esta documentación, el README y el guion de la exposición |

### 3. Prompt de diseño con restricciones técnicas (Room)

> Agrega una caché con Room que solo se use cuando no hay conexión. Con internet la app debe comportarse exactamente igual. Los errores del API (401, 403, 404) no deben usar la caché. Al cerrar sesión se borra todo. Agrega pruebas sin depender del emulador.

**Resultado:** `compartido/cache/CacheOffline.kt`, que solo usa la caché ante `IOException`, más `CacheOfflineTest` con un DAO en memoria (5 pruebas).

### 4. Prompt de diseño orientado a eventos (RabbitMQ + MongoDB)

> Publica un evento por cada acción exitosa que modifique datos, sin retrasar ni cambiar la respuesta. Si no hay AMQP_URL o MONGODB_URI, el API debe arrancar igual que antes. El consumidor solo confirma el mensaje cuando ya se guardó.

**Resultado:** el plugin `RegistroActividad` (hook `ResponseSent`), `ColaRabbitMq` con cola durable y `ack` manual, `ActividadMongoRepository` idempotente por `_id`, el endpoint `GET /api/actividad` documentado en Swagger y `ActividadTest` (5 pruebas).

### 5. Depuración guiada

> El backend no arranca en local: "Address already in use".

**Resultado:** el asistente identificó que otro proceso usaba el puerto 8080 y propuso levantar el API en 8081 sin modificar el repositorio (`PORT=8081` y `-PFINANZASMART_API_URL` al compilar).

## Buenas prácticas que seguimos

- **Secretos fuera del código.** Las claves (Neon, Brevo, Gemini) solo viven en `backend/.env` (ignorado por Git) y en las variables de entorno de Render. Nunca se pegan en prompts que terminen en archivos del repositorio.
- **El asistente no decide solo lo irreversible.** `push`, merge de PRs y despliegues los hace una persona del equipo.
- **Todo cambio generado tiene prueba o verificación manual documentada en el PR.**
- **Se rechaza código que el equipo no entiende.** Si una propuesta no se puede explicar en la revisión del PR, se pide al asistente una versión más simple.

## Evidencia

- Historial de ramas y Pull Requests en GitHub.
- Pruebas agregadas: `android/app/src/test/...` (`ValidacionTest`, `CacheOfflineTest`) y `backend/src/test/...` (`ActividadTest`).
- Ejecuciones de GitHub Actions en la pestaña **Actions** del repositorio.
