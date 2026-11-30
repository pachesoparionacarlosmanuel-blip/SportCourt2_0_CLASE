# Guía de Deployment — SportCourt 2.0

Esta guía cubre cómo llevar SportCourt 2.0 de un entorno local a un servidor real.
Sigue las reglas de [AGENTS.md](../AGENTS.md): MySQL es la fuente de verdad, no se
crean bases de datos nuevas y ningún cambio destructivo se hace sin autorización.

## 1. Requisitos del servidor

- Java 25 (JRE/JDK compatible con Java 25)
- MySQL 8+ accesible desde el servidor del backend
- Node.js 20+ (solo en la máquina donde se compile el CSS, no hace falta en producción)
- Un servidor de archivos estáticos para el frontend (Nginx, Apache, o cualquier hosting estático)

## 2. Base de datos

El backend corre con `spring.jpa.hibernate.ddl-auto=none`: **nunca crea ni modifica tablas
automáticamente**. La base de datos `sportcourt_clase` debe existir de antemano con la
estructura esperada.

Para actualizar la base existente al contrato de usuarios del Tercer Avance, sigue
el orden y las verificaciones de [Fase 1: estabilización de usuarios](FASE1_ESTABILIZACION_USUARIOS.md).
No ejecutes `schema.sql` sobre una base de producción como si fuera una migración.

La Fase 2 agrega los catálogos de deportes y niveles/edades de clases mediante
`backend/src/main/resources/sql/migrate_catalogos_deporte_clase.sql`. Es una migración
independiente, no la ejecuta Hibernate: revisa y aplica el archivo en la base existente
con el procedimiento autorizado para el entorno. La migración conserva los valores que
ya estén usados en `cancha.tipo` y `clase.nivel`; esta tarea no la ejecuta contra Aiven.
Después de aplicarla, verifica `GET /api/catalogos/deportes` y
`GET /api/catalogos/niveles-clase`.

El flujo de pagos académicos Yape agrega la tabla `pago` mediante
`backend/src/main/resources/sql/migrate_pagos_yape.sql`. Es una migración aditiva:
revísala, respalda la base existente y aplícala una sola vez con el procedimiento
autorizado antes de desplegar esta versión. No se ejecutó en Aiven y no se generan
pagos retroactivos para operaciones históricas. Mantén `ddl-auto=none`; no ejecutes
`schema.sql` como migración de producción.
La definición de `pago` en `schema.sql` se mantiene equivalente a la migración,
incluidas restricciones de importe positivo y asociación única; ambas usan sintaxis
compatible con MySQL 8.4 (`CHECK` y `DATETIME DEFAULT CURRENT_TIMESTAMP`).

Referencia del esquema, derivado directamente de las entidades JPA en
`backend/src/main/java/com/sportcourt/backend/model/` (no es un script para ejecutar
a ciegas — valida cada tabla contra tu base real antes de usarlo en un entorno nuevo):

```sql
CREATE TABLE usuarios (
  id       INT AUTO_INCREMENT PRIMARY KEY,
  nombre   VARCHAR(255),
  email    VARCHAR(255),
  password VARCHAR(255),
  rol      VARCHAR(255)
);

CREATE TABLE cancha (
  id          INT AUTO_INCREMENT PRIMARY KEY,
  tipo        VARCHAR(255),  -- sport
  nombre      VARCHAR(255),  -- name
  ubicacion   VARCHAR(255),  -- location
  precio      DOUBLE,        -- price
  estado      VARCHAR(255),  -- status
  descripcion VARCHAR(255),  -- description
  capacidad   INT,           -- capacity
  imagen      VARCHAR(255)   -- image
);

CREATE TABLE clase (
  id       INT AUTO_INCREMENT PRIMARY KEY,
  nombre   VARCHAR(255),  -- name
  icono    VARCHAR(255),  -- icon
  nivel    VARCHAR(255),  -- level
  horario  VARCHAR(255),  -- schedule
  profesor VARCHAR(255),  -- professor
  precio   DOUBLE,        -- price
  cupos    INT            -- slots
);

CREATE TABLE reserva (
  id           INT AUTO_INCREMENT PRIMARY KEY,
  usuario_id   INT,
  cancha_id    INT,
  fecha        DATE,
  hora_inicio  TIME,
  hora_fin     TIME,
  estado       VARCHAR(255)
);

CREATE TABLE inscripcion (
  id         INT AUTO_INCREMENT PRIMARY KEY,
  usuario_id INT,
  clase_id   INT,
  fecha      DATE,
  estado     VARCHAR(255)
);
```

Crea un usuario de MySQL con permisos solo sobre la base `sportcourt_clase` (no uses el
usuario root de MySQL en el backend).

## 3. Variables de entorno de producción

El backend nunca lleva credenciales en el código. Configura estas variables en el
entorno donde corra el `.jar` (systemd, Docker, panel del hosting, etc.):

| Variable | Valor en producción |
|---|---|
| `DB_URL` | `jdbc:mysql://<host-mysql>:3306/sportcourt_clase` |
| `DB_USERNAME` | usuario de MySQL con acceso solo a `sportcourt_clase` |
| `DB_PASSWORD` | contraseña real (nunca la del `.env.example`) |
| `SERVER_PORT` | puerto interno del backend (por defecto `8080`) |
| `MAIL_HOST` | servidor SMTP (default `smtp.gmail.com`) |
| `MAIL_PORT` | puerto SMTP (default `587`) |
| `MAIL_USERNAME` | cuenta/remitente SMTP |
| `MAIL_PASSWORD` | secreto SMTP o contraseña de aplicación |
| `MAIL_FROM` | remitente opcional; por defecto usa `MAIL_USERNAME` |
| `SPORTCOURT_YAPE_PHONE` | número de celular oficial para recibir por Yape; vacío hasta contar con dato confirmado |
| `SPORTCOURT_YAPE_RECIPIENT` | nombre oficial del destinatario Yape; vacío hasta confirmar el dato |
| `SPORTCOURT_YAPE_QR_PATH` | ruta privada al QR oficial PNG/JPEG; opcional |
| `SPORTCOURT_PAYMENT_EVIDENCE_DIR` | carpeta privada persistente para evidencias; default `./data/payment-evidence` |

El código no incluye una URL real de Aiven ni credenciales reales. Para una base
existente de Aiven u otro hosting MySQL, `DB_URL` debe ser la URL JDBC proporcionada
por el proveedor, con SSL/parámetros solo si el proveedor los requiere.

Yape es una transferencia revisada manualmente, no una integración bancaria. No se
deben pedir ni guardar claves Yape, OTP o contraseñas bancarias. No configures un QR o
número de ejemplo como si fuera el dato oficial. La evidencia queda fuera del frontend
estático; restringe el acceso al directorio y conserva respaldos según la política del
entorno. Las descargas pasan por la API con comprobación de propietario/ADMIN.

En PowerShell, configura los valores oficiales únicamente en el entorno local/de
producción protegido, nunca en Git:

```powershell
$env:SPORTCOURT_YAPE_PHONE = '<numero-oficial>'
$env:SPORTCOURT_YAPE_RECIPIENT = '<nombre-oficial-del-destinatario>'
$env:SPORTCOURT_YAPE_QR_PATH = '<ruta-privada-al-qr-oficial.png>'
$env:SPORTCOURT_PAYMENT_EVIDENCE_DIR = '<ruta-privada-persistente>'
```

Los valores entre `<...>` son marcadores: no son datos utilizables. La ruta del QR
debe señalar a un archivo PNG/JPEG legible fuera del repositorio. El endpoint
`GET /api/pagos/yape/qr` requiere autenticación y no almacena la imagen en el frontend.
Si el QR no está configurado o no es válido, la API lo informa y la interfaz advierte
al cliente. Puede usarse el QR, el celular o ambos; al menos uno debe estar configurado
para continuar. Antes de transferir, el cliente debe verificar el destinatario en Yape.
La validación del pago sigue siendo manual.

### Bootstrap temporal del primer administrador

El bootstrap está desactivado por defecto. Solo intenta crear el administrador
cuando `SPORTCOURT_BOOTSTRAP_ADMIN_ENABLED=true` y la tabla `usuarios` está vacía.
El servicio valida los seis datos obligatorios, aplica las reglas existentes de
ADMIN/DNI/usuario/nombres y guarda la contraseña con el `PasswordEncoder` BCrypt
de la aplicación. El correo debe tener el formato
`PrimerNombrePrimerApellido_Administrador@sportcourt.com.pe`. La contraseña
debe tener entre 8 caracteres y 72 bytes UTF-8. Si ya hay cualquier usuario,
no crea otra cuenta.

Para ejecutarlo temporalmente en PowerShell desde la raíz del proyecto:

```powershell
Set-Location .\backend
$env:SPORTCOURT_BOOTSTRAP_ADMIN_ENABLED = 'true'
$env:ADMIN_BOOTSTRAP_EMAIL = Read-Host 'Correo ADMIN (formato PrimerNombrePrimerApellido_Administrador@sportcourt.com.pe)'
$env:ADMIN_BOOTSTRAP_DNI = Read-Host 'DNI de 8 dígitos'
$env:ADMIN_BOOTSTRAP_NOMBRES = Read-Host 'Nombres'
$env:ADMIN_BOOTSTRAP_APELLIDOS = Read-Host 'Apellidos'
$env:ADMIN_BOOTSTRAP_USUARIO = Read-Host 'Nombre de usuario'

$securePassword = Read-Host 'Contraseña ADMIN (mínimo 8 caracteres)' -AsSecureString
$passwordPointer = [IntPtr]::Zero
try {
    $passwordPointer = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($securePassword)
    $env:ADMIN_BOOTSTRAP_PASSWORD = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($passwordPointer)
}
finally {
    if ($passwordPointer -ne [IntPtr]::Zero) {
        [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($passwordPointer)
    }
    $securePassword.Dispose()
}

$bootstrapVariables = @(
    'SPORTCOURT_BOOTSTRAP_ADMIN_ENABLED',
    'ADMIN_BOOTSTRAP_EMAIL',
    'ADMIN_BOOTSTRAP_PASSWORD',
    'ADMIN_BOOTSTRAP_DNI',
    'ADMIN_BOOTSTRAP_NOMBRES',
    'ADMIN_BOOTSTRAP_APELLIDOS',
    'ADMIN_BOOTSTRAP_USUARIO'
)
try {
    .\mvnw.cmd spring-boot:run
}
finally {
    foreach ($variable in $bootstrapVariables) {
        Remove-Item "Env:\$variable" -ErrorAction SilentlyContinue
    }
    Remove-Variable passwordPointer, securePassword -ErrorAction SilentlyContinue
}
```

Cuando el log indique que el bootstrap terminó, detén el backend con `Ctrl+C`.
El bloque `finally` elimina las variables de esa sesión de PowerShell incluso si
el backend falla o se detiene. Después inicia el backend normalmente, sin definir
ninguna de ellas:

```powershell
.\mvnw.cmd spring-boot:run
```

El segundo inicio deja el mecanismo desactivado. No mantengas el backend activo
con las variables de bootstrap configuradas en una sesión que se reutilizará.
No compartas ni registres los valores introducidos; el backend nunca imprime la
contraseña ni su hash.

## 4. Build y ejecución del backend

```bash
Set-Location .\backend
.\mvnw.cmd clean package -DskipTests
# Para ejecutar los tests actuales antes del build:
# .\mvnw.cmd clean package
java -jar target/backend-0.0.1-SNAPSHOT.jar
```

Para mantenerlo corriendo como servicio, usa systemd, Docker o el gestor de procesos
que uses en tu hosting (pm2, supervisor, etc.), inyectando las variables de entorno
de la sección anterior.

## 5. Build y despliegue del frontend

```bash
npm.cmd install
npm.cmd run build:css   # genera frontend/assets/css/app.min.css minificado
```

Sube el contenido de la carpeta [frontend/](../frontend/) (los `.html` y `assets/`) a tu
servidor estático (Nginx, Apache, Netlify, un bucket estático, etc.). El frontend no
necesita Node ni Java en producción, son archivos estáticos.

## 6. Ajustes obligatorios antes de ir a producción

Estos tres archivos tienen valores de **desarrollo local** (`localhost`) que hay que
actualizar para el dominio real. Ningún cambio se hace automáticamente — repórtalos
como pendientes de autorización antes de tocarlos:

- **`frontend/assets/js/app.js`** — `const API_URL = 'http://localhost:8080/api';` (línea 1)
  debe apuntar al dominio real del backend (con HTTPS en producción).
- **`backend/src/main/java/com/sportcourt/backend/config/CorsConfig.java`** —
  el bean `CorsConfigurationSource` (`setAllowedOrigins`) solo permite `localhost:3000` /
  `localhost:5500` / `127.0.0.1:5500`; debe incluir el dominio real donde se sirva el
  frontend. Esta fuente está conectada en `SecurityConfig.java` vía `.cors(...)` — no
  cambiar solo un archivo sin el otro.
- **Content-Security-Policy** en el `<meta>` de cada `.html` (`connect-src`) y en
  `SecurityConfig.java` — ambos apuntan a `http://localhost:8080`; deben apuntar al
  dominio real del backend.

## 7. Checklist de seguridad para producción

- [ ] HTTPS habilitado en backend y frontend (las cookies de sesión y CSRF deben ir
      con `Secure` en producción).
- [ ] `DB_PASSWORD` y demás variables gestionadas por el hosting/secret manager, nunca
      committeadas.
- [ ] CORS y CSP actualizados al dominio real (paso 6).
- [ ] Evaluar si `/swagger-ui/**` y `/v3/api-docs/**` deben quedar públicos en
      producción o restringirse (hoy están abiertos para facilitar el desarrollo;
      ver `SecurityConfig.java`).
- [ ] Backups periódicos de la base `sportcourt_clase` configurados fuera de este repo.

## 8. Verificación post-deploy

1. `GET https://<tu-backend>/api/canchas` responde `200` con la lista real de MySQL.
2. Login funciona y la cookie de sesión se setea correctamente sobre HTTPS.
3. Una reserva de prueba aparece en la tabla `reserva` de MySQL.
4. `https://<tu-backend>/swagger-ui/index.html` carga (si decidiste dejarlo público).
