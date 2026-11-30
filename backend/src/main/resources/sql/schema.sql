-- =========================================================
-- SportCourt 2.0 - Esquema físico de base de datos
-- MySQL
-- =========================================================

CREATE DATABASE IF NOT EXISTS sportcourt_clase
    CHARACTER SET utf8mb4
    COLLATE utf8mb4_unicode_ci;

USE sportcourt_clase;

-- =========================================================
-- TABLA: usuarios
-- =========================================================

CREATE TABLE IF NOT EXISTS usuarios (
    id INT AUTO_INCREMENT PRIMARY KEY,
    dni VARCHAR(8) NULL UNIQUE,
    nombres VARCHAR(100) NULL,
    apellidos VARCHAR(100) NULL,
    usuario VARCHAR(50) NULL UNIQUE,
    nombre VARCHAR(201) NOT NULL,
    email VARCHAR(150) NOT NULL UNIQUE,
    password VARCHAR(255) NOT NULL,
    rol VARCHAR(20) NOT NULL,
    estado VARCHAR(20) NOT NULL DEFAULT 'ACTIVO'
);

-- =========================================================
-- TABLA: cancha
-- =========================================================

CREATE TABLE IF NOT EXISTS cancha (
    id INT AUTO_INCREMENT PRIMARY KEY,
    tipo VARCHAR(50) NOT NULL,
    nombre VARCHAR(100) NOT NULL,
    ubicacion VARCHAR(150) NOT NULL,
    precio DOUBLE NOT NULL,
    estado VARCHAR(30) NOT NULL,
    descripcion VARCHAR(255) NOT NULL,
    capacidad INT NULL,
    imagen VARCHAR(500) NULL
);

-- =========================================================
-- TABLA: clase
-- =========================================================

CREATE TABLE IF NOT EXISTS clase (
    id INT AUTO_INCREMENT PRIMARY KEY,
    nombre VARCHAR(100) NOT NULL,
    icono VARCHAR(100) NOT NULL,
    nivel VARCHAR(50) NOT NULL,
    horario VARCHAR(100) NOT NULL,
    profesor VARCHAR(100) NOT NULL,
    precio DOUBLE NOT NULL,
    cupos INT NOT NULL
);

-- =========================================================
-- TABLA: reserva
-- =========================================================

CREATE TABLE IF NOT EXISTS reserva (
    id INT AUTO_INCREMENT PRIMARY KEY,
    usuario_id INT NOT NULL,
    cancha_id INT NOT NULL,
    fecha DATE NOT NULL,
    hora_inicio TIME NOT NULL,
    hora_fin TIME NOT NULL,
    estado VARCHAR(30) NOT NULL,

    CONSTRAINT fk_reserva_usuario
        FOREIGN KEY (usuario_id)
        REFERENCES usuarios(id),

    CONSTRAINT fk_reserva_cancha
        FOREIGN KEY (cancha_id)
        REFERENCES cancha(id)
);

-- =========================================================
-- TABLA: inscripcion
-- =========================================================

CREATE TABLE IF NOT EXISTS inscripcion (
    id INT AUTO_INCREMENT PRIMARY KEY,
    usuario_id INT NOT NULL,
    clase_id INT NOT NULL,
    fecha DATE NOT NULL,
    estado VARCHAR(30) NOT NULL,

    CONSTRAINT fk_inscripcion_usuario
        FOREIGN KEY (usuario_id)
        REFERENCES usuarios(id),

    CONSTRAINT fk_inscripcion_clase
        FOREIGN KEY (clase_id)
        REFERENCES clase(id)
);

-- =========================================================
-- TABLA: codigo_verificacion
-- Códigos temporales para verificar el registro y recuperar la
-- contraseña (también en sql/codigo_verificacion.sql).
-- =========================================================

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

-- =========================================================
-- TABLA: pago (flujo académico Yape, validación manual)
-- Ejecutar la migración versionada migrate_pagos_yape.sql
-- para añadir pagos a una base existente.
-- =========================================================

CREATE TABLE IF NOT EXISTS pago (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    codigo VARCHAR(32) NOT NULL,
    reserva_id INT NULL,
    inscripcion_id INT NULL,
    usuario_id INT NOT NULL,
    importe DECIMAL(10, 2) NOT NULL,
    metodo VARCHAR(20) NOT NULL DEFAULT 'YAPE',
    numero_operacion VARCHAR(80) NULL,
    fecha_pago DATETIME NULL,
    estado VARCHAR(30) NOT NULL DEFAULT 'PENDIENTE',
    comprobante_key VARCHAR(80) NULL,
    comprobante_tipo VARCHAR(40) NULL,
    validado_por INT NULL,
    validado_en DATETIME NULL,
    motivo_rechazo VARCHAR(255) NULL,
    creado_en DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_pago_codigo UNIQUE (codigo),
    CONSTRAINT uq_pago_reserva UNIQUE (reserva_id),
    CONSTRAINT uq_pago_inscripcion UNIQUE (inscripcion_id),
    CONSTRAINT uq_pago_numero_operacion UNIQUE (numero_operacion),
    CONSTRAINT fk_pago_reserva FOREIGN KEY (reserva_id) REFERENCES reserva(id),
    CONSTRAINT fk_pago_inscripcion FOREIGN KEY (inscripcion_id) REFERENCES inscripcion(id),
    CONSTRAINT fk_pago_usuario FOREIGN KEY (usuario_id) REFERENCES usuarios(id),
    CONSTRAINT fk_pago_validador FOREIGN KEY (validado_por) REFERENCES usuarios(id),
    CONSTRAINT ck_pago_importe_positivo CHECK (importe > 0),
    CONSTRAINT ck_pago_una_operacion CHECK (
        (reserva_id IS NOT NULL AND inscripcion_id IS NULL)
        OR (reserva_id IS NULL AND inscripcion_id IS NOT NULL)
    ),
    INDEX idx_pago_estado_creado (estado, creado_en)
) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

-- =========================================================
-- Fin del esquema
-- =========================================================