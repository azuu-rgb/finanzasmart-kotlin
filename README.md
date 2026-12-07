# FinanzaSmart

Aplicación de finanzas personales y familiares. Permite registrar ingresos y gastos, definir presupuestos por categoría con alertas, ahorrar para metas, compartir las finanzas con la familia (roles e invitaciones) y recibir consejos de ahorro generados con inteligencia artificial.

## Problema que resuelve

Muchas familias no saben en qué se va su dinero cada mes: los gastos se reparten entre varias personas, cuentas y tarjetas, y nadie tiene la foto completa. FinanzaSmart concentra los movimientos de cada integrante en un espacio familiar, avisa cuando un presupuesto está por agotarse, proyecta el gasto de los próximos meses y sugiere acciones concretas de ahorro con base en los datos reales del usuario.

## Arquitectura

```
finanzasmart-kotlin/
├── backend/   API REST en Kotlin (Ktor) + PostgreSQL en la nube (Neon)
├── android/   App Android en Kotlin + Jetpack Compose
└── render.yaml  Despliegue del API en Render
```

Ambos proyectos siguen **Screaming Architecture**: los paquetes se organizan por funcionalidad del negocio y no por tipo técnico. Al abrir el código se lee de qué trata la aplicación:

```
mx.finanzasmart(.app)/
├── autenticacion/   registro, verificación por correo, login, sesión
├── movimientos/     ingresos y gastos, cuentas y categorías
├── presupuestos/    límites mensuales por categoría y alertas
├── metas/           metas de ahorro y aportes
├── familia(s)/      familia, integrantes, roles e invitaciones
├── notificaciones/
├── analisis/        reportes, proyección de gasto y recomendaciones
├── consejos/        consejos de ahorro con Google Gemini
├── perfil/
├── actividad/       bitácora de eventos: RabbitMQ → MongoDB (backend)
└── compartido/      infraestructura común (red, base de datos, caché Room, seguridad, UI)
```

Dentro de cada funcionalidad. En la app el flujo es `ui → viewmodels → services → repositories → API`:

| Capa | Backend | Android |
|---|---|---|
| `entities/` | Modelos y DTOs | Modelos serializables |
| `repositories/` | Acceso a PostgreSQL (SQL) | Llamadas al API REST (Ktor Client) |
| `services/` | Reglas de negocio | Reglas de negocio y validaciones antes de llamar al API |
| `controllers/` | Rutas HTTP documentadas en OpenAPI | — |
| `viewmodels/` | — | Estado de pantalla (MVVM); solo llaman a los services |
| `ui/` | — | Pantallas Jetpack Compose |

## Tecnologías

| Componente | Tecnología |
|---|---|
| App móvil | Kotlin, Jetpack Compose, Material 3, Navigation Compose, ViewModel, Ktor Client, DataStore + Android Keystore |
| API | Kotlin, Ktor 3, kotlinx.serialization, HikariCP, JWT (access + refresh con rotación), Argon2id |
| Documentación | OpenAPI 3 + Swagger UI |
| Base de datos | PostgreSQL en Neon (nube) |
| Servicios de terceros | Google Gemini (consejos de ahorro), Brevo (correos de verificación e invitaciones) |
| Cola de mensajes | RabbitMQ (CloudAMQP) para los eventos de actividad |
| Base NoSQL | MongoDB (Atlas) para la bitácora de actividad |
| Persistencia local | Room como caché para el modo sin conexión |
| Idiomas | Español (predeterminado) e inglés (`values-en/`) |
| CI/CD | GitHub Actions (pruebas, APK, Release y despliegue en Render) |
| Despliegue | Docker en Render |

## Funcionalidades adicionales

- **Modo sin conexión (Room).** Cada consulta del API se guarda en la tabla `respuestas_cache`. Si no hay internet, la app muestra la última información guardada; con conexión se comporta igual que siempre. Al cerrar sesión la caché se borra. Código: `android/.../compartido/cache/`.
- **Bitácora de actividad orientada a eventos (RabbitMQ + MongoDB).** Cada acción exitosa que modifica datos (registrar un movimiento, aportar a una meta, invitar a la familia...) se publica en la cola durable `finanzasmart.actividad`. Un consumidor confirma el mensaje solo después de guardarlo en la colección `actividad` de MongoDB. Se consulta en `GET /api/actividad`. Si no se configuran `AMQP_URL` ni `MONGODB_URI`, el API usa una cola en memoria y funciona igual. Código: `backend/.../actividad/`.
- **Multilenguaje.** Todos los textos de la interfaz están en `res/values/strings.xml` y traducidos en `res/values-en/strings.xml`. La app cambia de idioma según la configuración del teléfono.
- **Uso de IA documentado.** Ver [docs/uso-de-ia.md](docs/uso-de-ia.md).

## API y Swagger

- Swagger UI: `https://finanzasmart-api.onrender.com/swagger`
- Especificación OpenAPI: `https://finanzasmart-api.onrender.com/api/openapi.json`

Todas las rutas protegidas usan `Authorization: Bearer <accessToken>`. En Swagger usa el botón **Authorize** con el token que devuelve `POST /api/auth/login`.

## Ejecutar el backend

Requisitos: JDK 21 y una base de datos PostgreSQL.

```bash
cd backend
export DATABASE_URL="postgresql://usuario:contraseña@host/finanzasmart?sslmode=require"
export JWT_SECRET="una-cadena-larga-y-aleatoria"
export CODE_PEPPER="otra-cadena-larga-y-aleatoria"
export MAIL_DRIVER=consola          # en desarrollo, los códigos se imprimen en la consola
./gradlew run                       # http://localhost:8080/swagger
./gradlew test
```

Las migraciones SQL (`src/main/resources/db/migraciones`) se aplican solas al arrancar.

Variables opcionales: `GEMINI_API_KEY`, `GEMINI_MODEL`, `BREVO_API_KEY`, `MAIL_FROM_EMAIL`, `MAIL_FROM_NAME`, `PUBLIC_URL`, `WEB_BASE_URL` (URL pública del API para los enlaces de invitación), `PORT`, `AMQP_URL` (RabbitMQ, p. ej. `amqps://usuario:clave@host/vhost` de CloudAMQP), `MONGODB_URI` (p. ej. `mongodb+srv://...` de MongoDB Atlas) y `MONGODB_DB` (por defecto `finanzasmart`).

Para desarrollo local se pueden guardar en `backend/.env` (está en `.gitignore`) y cargarlas con:

```bash
set -a && . ./.env && set +a && ./gradlew run
```

## Ejecutar la app Android

1. Abre la carpeta `android/` en Android Studio.
2. En `android/gradle.properties` ajusta `FINANZASMART_API_URL`:
   - Emulador con el API local: `http://10.0.2.2:8080/api/`
   - API en Render: `https://finanzasmart-api.onrender.com/api/`
3. Ejecuta la configuración `app`.

Los enlaces de invitación `finanzasmart://invitaciones/{token}` abren la app directamente en la pantalla para aceptar la invitación.

## Despliegue en Render

El archivo `render.yaml` crea el servicio web a partir de `backend/Dockerfile`. En Render configura `DATABASE_URL` (cadena de conexión de Neon), `BREVO_API_KEY`, `MAIL_FROM_EMAIL`, `GEMINI_API_KEY`, `PUBLIC_URL`, `WEB_BASE_URL`, `AMQP_URL` y `MONGODB_URI`.

## CI/CD (GitHub Actions)

| Flujo | Cuándo corre | Qué hace |
|---|---|---|
| `.github/workflows/android.yml` | PRs y `main` con cambios en `android/` | Pruebas unitarias, compila el APK y lo publica como artefacto. Con una etiqueta `v*` crea un Release con el APK. |
| `.github/workflows/backend.yml` | PRs y `main` con cambios en `backend/` | Pruebas, JAR, imagen Docker y, en `main`, despliegue en Render. |

Configuración en GitHub (Settings → Secrets and variables → Actions):

- Variable `FINANZASMART_API_URL`: URL del API en Render, para que el APK del CI apunte a la nube.
- Secreto `RENDER_DEPLOY_HOOK_URL`: Deploy Hook del servicio en Render. Si se usa, conviene desactivar el *Auto-Deploy* de Render para que solo se despliegue cuando las pruebas pasan.

Para publicar un APK descargable:

```bash
git tag v1.0.0 && git push origin v1.0.0
```

## Flujo de trabajo en Git

- `main` solo recibe cambios mediante Pull Request.
- Cada funcionalidad se desarrolla en una rama `feature/<nombre>`.
- Cada PR debe ser revisado por otro integrante antes de hacer merge.
- El CI debe pasar antes de hacer merge.

## Documentación adicional

- [Uso de IA en el desarrollo](docs/uso-de-ia.md)
- [Presentación de la exposición](docs/presentacion.html)
