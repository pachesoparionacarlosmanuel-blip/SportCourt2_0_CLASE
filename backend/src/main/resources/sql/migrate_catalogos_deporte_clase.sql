-- Catálogos para los campos existentes cancha.tipo y clase.nivel.
-- No se agregan relaciones a las tablas de negocio para conservar su esquema.

CREATE TABLE IF NOT EXISTS catalogo_deporte (
    id INT AUTO_INCREMENT PRIMARY KEY,
    valor VARCHAR(100) NOT NULL,
    CONSTRAINT uq_catalogo_deporte_valor UNIQUE (valor)
) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS catalogo_nivel_clase (
    id INT AUTO_INCREMENT PRIMARY KEY,
    valor VARCHAR(100) NOT NULL,
    CONSTRAINT uq_catalogo_nivel_clase_valor UNIQUE (valor)
) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

INSERT IGNORE INTO catalogo_deporte (valor)
VALUES ('Fulbito'), ('Fútbol'), ('Tenis'), ('Piscina'), ('Vóley');

INSERT IGNORE INTO catalogo_nivel_clase (valor)
VALUES ('6–12 años'), ('Adultos'), ('Todas las edades'), ('18+ años'),
       ('Adultos mayores'), ('principiante'), ('intermedio'), ('avanzado');

-- Conserva valores ya usados por las filas actuales para que puedan seguir
-- consultándose y editándose al activar la validación del catálogo.
INSERT IGNORE INTO catalogo_deporte (valor)
SELECT DISTINCT TRIM(tipo)
FROM cancha
WHERE tipo IS NOT NULL AND TRIM(tipo) <> '';

INSERT IGNORE INTO catalogo_nivel_clase (valor)
SELECT DISTINCT TRIM(nivel)
FROM clase
WHERE nivel IS NOT NULL AND TRIM(nivel) <> '';
