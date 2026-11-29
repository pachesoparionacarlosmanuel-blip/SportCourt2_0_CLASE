-- SportCourt 2.0 - Migracion aditiva para el Tercer Avance
-- Motor objetivo: MySQL 8.4 / Aiven
--
-- Ejecutar una sola vez sobre la base existente sportcourt_clase, despues
-- de respaldo y revision. No elimina columnas, filas ni relaciones.
-- No es ejecutado por Hibernate: ddl-auto permanece en none.
--
-- Las columnas de identidad nuevas quedan NULL para preservar filas actuales
-- hasta completar sus datos con una fuente validada. Las altas de la nueva
-- aplicacion las validan como obligatorias. UNIQUE permite varias filas NULL
-- en MySQL y evita duplicados para los valores ya informados.

USE sportcourt_clase;

ALTER TABLE usuarios
    MODIFY COLUMN nombre VARCHAR(201) NOT NULL,
    ADD COLUMN dni VARCHAR(8) NULL,
    ADD COLUMN nombres VARCHAR(100) NULL,
    ADD COLUMN apellidos VARCHAR(100) NULL,
    ADD COLUMN usuario VARCHAR(50) NULL,
    ADD COLUMN estado VARCHAR(20) NOT NULL DEFAULT 'ACTIVO',
    ADD CONSTRAINT uq_usuarios_dni UNIQUE (dni),
    ADD CONSTRAINT uq_usuarios_usuario UNIQUE (usuario);

-- La tabla no estaba presente en la instancia Aiven descrita para el proyecto.
-- Incluye los datos temporales que necesita el registro verificado actual.
CREATE TABLE IF NOT EXISTS codigo_verificacion (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    email VARCHAR(150) NOT NULL,
    tipo VARCHAR(20) NOT NULL,
    codigo_hash VARCHAR(100) NOT NULL,
    nombre VARCHAR(201) NULL,
    dni VARCHAR(8) NULL,
    nombres VARCHAR(100) NULL,
    apellidos VARCHAR(100) NULL,
    usuario VARCHAR(50) NULL,
    password_hash VARCHAR(255) NULL,
    intentos INT NOT NULL DEFAULT 0,
    usado BOOLEAN NOT NULL DEFAULT FALSE,
    expira_en DATETIME NOT NULL,
    creado_en DATETIME NOT NULL,
    INDEX idx_codigo_email_tipo (email, tipo, creado_en)
);