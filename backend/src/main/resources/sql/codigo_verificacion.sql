-- =========================================================
-- SportCourt 2.0 - Tabla de códigos de verificación
-- MySQL - base de datos existente: sportcourt_clase
--
-- Necesaria para el registro con verificación de correo y la
-- recuperación de contraseña. Como spring.jpa.hibernate.ddl-auto=none,
-- Hibernate NO crea esta tabla: hay que ejecutar este script una vez.
--
-- Es seguro: solo crea la tabla si no existe. No borra ni modifica
-- ninguna tabla ni dato existente.
--
-- Uso:
--   mysql -u <usuario> -p sportcourt_clase < codigo_verificacion.sql
-- =========================================================

USE sportcourt_clase;

CREATE TABLE IF NOT EXISTS codigo_verificacion (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    email VARCHAR(150) NOT NULL,
    tipo VARCHAR(20) NOT NULL,               -- REGISTRO | RECUPERACION
    codigo_hash VARCHAR(100) NOT NULL,       -- hash BCrypt del código (nunca el código en claro)
    nombre VARCHAR(201) NULL,                -- nombre completo temporal del registro
    dni VARCHAR(8) NULL,
    nombres VARCHAR(100) NULL,
    apellidos VARCHAR(100) NULL,
    usuario VARCHAR(50) NULL,
    password_hash VARCHAR(255) NULL,         -- solo registro pendiente: contraseña en BCrypt
    intentos INT NOT NULL DEFAULT 0,
    usado BOOLEAN NOT NULL DEFAULT FALSE,
    expira_en DATETIME NOT NULL,
    creado_en DATETIME NOT NULL,

    INDEX idx_codigo_email_tipo (email, tipo, creado_en)
);
