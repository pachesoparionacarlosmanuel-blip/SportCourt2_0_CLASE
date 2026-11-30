# SportCourt 2.0

Sistema web para la gestión de canchas deportivas, clases, reservas e inscripciones.

## Arquitectura

```
Frontend (HTML/CSS/JavaScript/Tailwind)
        ↓
REST API
        ↓
Backend (Spring Boot / Java)
        ↓
MySQL
```

> El Frontend presenta, el Backend decide y MySQL almacena.

Las reglas de trabajo y la metodología del proyecto están definidas en [AGENTS.md](AGENTS.md).

## Stack tecnológico

- **Backend:** Java 25, Spring Boot 4.1.1, Spring Data JPA, Spring Security, MySQL
- **Frontend:** HTML, CSS, JavaScript (sin frameworks), Tailwind CSS
- **Testing:** JUnit 5 + Mockito (backend), H2 en memoria para tests de integración
- **CI:** GitHub Actions (`.github/workflows/validar-proyecto.yml`)

## Estructura del repositorio

```
├── backend/                    # API REST (Spring Boot)
│   └── src/main/java/com/sportcourt/backend/
│       ├── controller/          # Endpoints REST
│       ├── service/             # Lógica de negocio
│       ├── repository/          # Spring Data JPA
│       ├── model/               # Entidades JPA
│       ├── dto/                 # DTOs con validación (@Valid)
│       ├── config/               # Seguridad, CORS
│       └── exception/           # Manejo centralizado de errores
├── frontend/                   # Páginas estáticas + assets del cliente
│   ├── assets/
│   │   ├── css/                  # Tailwind (app.css fuente, app.min.css generado)
│   │   └── js/                   # app.js, comprobante.js y consumo de la API REST
│   ├── index.html, login.html, canchas.html, clases.html,
│   │   reservas.html, perfil.html, admin.html, comprobante.html
├── docs/                        # Documentación del proyecto por fase
├── .github/workflows/           # CI (GitHub Actions)
├── package.json                 # Build de Tailwind CSS (raíz del repo)
└── AGENTS.md                    # Reglas y metodología del proyecto
```

## Requisitos previos

- Java 25
- Node.js 20+ (solo para compilar Tailwind CSS)
- MySQL 8+, con la base de datos `sportcourt_clase` ya creada (ver [docs/DEPLOYMENT.md](docs/DEPLOYMENT.md) para el esquema de tablas)

## Configuración

El backend requiere variables de entorno para conectarse a MySQL. Existe
[`backend/.env.example`](backend/.env.example) con nombres y valores de ejemplo; no
contiene credenciales reales y no debe usarse como archivo de producción.

Variables usadas (ver [backend/src/main/resources/application.properties](backend/src/main/resources/application.properties)):

| Variable | Requerida | Descripción |
|---|---|---|
| `DB_URL` | No (default `jdbc:mysql://localhost:3306/sportcourt_clase`) | URL JDBC de MySQL |
| `DB_USERNAME` | Sí | Usuario de MySQL |
| `DB_PASSWORD` | Sí | Contraseña de MySQL |
| `SERVER_PORT` | No (default `8080`) | Puerto del backend |
| `MAIL_HOST` | No (default `smtp.gmail.com`) | Servidor SMTP |
| `MAIL_PORT` | No (default `587`) | Puerto SMTP |
| `MAIL_USERNAME` | Sí para enviar correo | Cuenta remitente SMTP |
| `MAIL_PASSWORD` | Sí para enviar correo | Contraseña de aplicación/token SMTP |
| `MAIL_FROM` | No (default `MAIL_USERNAME`) | Dirección remitente |
| `SPORTCOURT_YAPE_PHONE` | No | Número oficial de celular Yape; vacío hasta configurar el dato real |
| `SPORTCOURT_YAPE_RECIPIENT` | No | Nombre oficial del destinatario; vacío hasta confirmar el dato |
| `SPORTCOURT_YAPE_QR_PATH` | No | Ruta privada a imagen PNG/JPEG del QR oficial; no se incluye en el repositorio |
| `SPORTCOURT_PAYMENT_EVIDENCE_DIR` | No | Carpeta privada para evidencia; default `./data/payment-evidence` |

Nunca se ponen credenciales en el código ni en el repositorio.
No se solicitan claves Yape, OTP ni contraseñas bancarias.

## Reserva, inscripción y pago Yape

Al reservar una cancha o inscribirse a una clase, el backend valida disponibilidad,
guarda la operación y crea un pago Yape `PENDIENTE` por el importe calculado desde la
tarifa vigente. El cliente puede enviar el número de operación y una imagen PNG/JPEG
(máximo 5 MB); la evidencia cambia el pago a `PENDIENTE_VALIDACION`, no a `PAGADO`.
Un administrador revisa la evidencia y confirma o rechaza manualmente. El dueño de la
operación y ADMIN pueden consultar su comprobante interno en `comprobante.html`, que
se imprime o guarda como PDF desde el navegador. No es factura ni boleta electrónica.
Si el pago se rechaza, la reserva/inscripción permanece activa y el cliente puede
reenviar la evidencia en el mismo registro de pago; no se crea otra fila que choque
con la restricción única de la operación.

La tabla nueva `pago` requiere aplicar manualmente y con respaldo
[`migrate_pagos_yape.sql`](backend/src/main/resources/sql/migrate_pagos_yape.sql) a la
base existente antes de usar la versión. No se ejecutó en Aiven; Hibernate conserva
`ddl-auto=none`. La migración no crea pagos retroactivos para reservas o inscripciones
históricas.

## Cómo correr el backend

```bash
Set-Location .\backend
.\mvnw.cmd spring-boot:run
```

El backend queda disponible en `http://localhost:8080`.

## Cómo correr el frontend

El frontend son páginas estáticas que consumen la API REST, ubicadas en [frontend/](frontend/). Cualquier servidor estático sirve (por ejemplo, la extensión "Live Server" de VS Code abriendo `frontend/index.html` en el puerto `5500`, que ya está permitido en la configuración CORS del backend).

Para compilar el CSS de Tailwind:

```bash
npm.cmd install
npm.cmd run dev        # compila con watch mode, para desarrollo
npm.cmd run build:css  # compila minificado, para producción
```

## Tests

```bash
# Backend (perfil test/H2; conteo verificado en la suite completa)
Set-Location .\backend
.\mvnw.cmd test

# Frontend (sintaxis y pruebas Node.js)
Set-Location ..
npm.cmd test
```

Última ejecución completa de esta versión: backend `257/257` y frontend `10/10`,
sin fallos. Las pruebas backend de pago usan H2; no prueban conectividad con Aiven.

Ambos corren automáticamente en cada push/PR vía GitHub Actions.

## Documentación de la API

Con el backend corriendo, la documentación interactiva (OpenAPI/Swagger) está disponible en:

```
http://localhost:8080/swagger-ui/index.html
```

## Roles del sistema

- **Visitante:** ve información pública, canchas y clases disponibles; puede acceder al login.
- **Usuario:** inicia sesión, reserva/cancela canchas, se inscribe a clases, consulta su perfil.

> **Regla de reservas:** una reserva ocupa la cancha completa. Si ya existe una reserva
> activa que se superpone en la misma cancha y fecha, la nueva se rechaza con 409. El campo
> `capacidad` de la cancha es solo informativo (personas que caben) y puede quedar NULL.
- **Administrador:** gestiona canchas, clases, usuarios, reservas, inscripciones y pagos
  Yape pendientes desde el panel admin.

Detalle completo de permisos en [AGENTS.md](AGENTS.md#8-roles-del-sistema).
El flujo del cliente, estados y límites verificados se describen en
[docs/MANUAL_USUARIO.md](docs/MANUAL_USUARIO.md) y [docs/PROYECTO_STATUS.md](docs/PROYECTO_STATUS.md).

## Entrega (ZIP limpio)

Para entregar solo el código fuente (sin `node_modules`, `backend/target` ni `.git`),
genera el ZIP a partir del último commit; `git archive` incluye únicamente los archivos
versionados:

```bash
git archive --format=zip -o SportCourt2.0.zip HEAD
```

Tras descomprimirlo: `npm.cmd install` recrea `node_modules` (solo hace falta para recompilar
el CSS, `app.min.css` ya viene versionado) y `.\backend\mvnw.cmd -f backend\pom.xml package`
recrea `backend\target`.

## Documentación adicional

- [docs/PROYECTO_STATUS.md](docs/PROYECTO_STATUS.md) — estado y progreso por fase
- [docs/DEPLOYMENT.md](docs/DEPLOYMENT.md) — guía de despliegue
- [docs/MANUAL_USUARIO.md](docs/MANUAL_USUARIO.md) — manual de usuario por rol
