-- SportCourt 2.0: pagos académicos con validación manual de Yape.
-- Ejecutar una vez en la base existente sportcourt_clase tras respaldo/revisión.
-- No elimina ni modifica datos existentes. Hibernate permanece con ddl-auto=none.
-- Cada fila corresponde a una reserva O una inscripción (no ambas).

USE sportcourt_clase;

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
