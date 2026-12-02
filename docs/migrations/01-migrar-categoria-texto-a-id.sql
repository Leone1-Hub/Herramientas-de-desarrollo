-- Migración de Producto.categoria (VARCHAR) a productos.categoria_id (BIGINT).
-- Motor objetivo: MySQL 8.x. Ejecutar en la base Mitienda antes de arrancar
-- la versión nueva de la aplicación.
--
-- IMPORTANTE:
-- 1. Realiza un backup de la base de datos.
-- 2. Este script conserva la columna antigua productos.categoria como respaldo.
-- 3. Revisa los resultados de las consultas de diagnóstico antes de ejecutar
--    el script 02, que hace obligatoria la FK.
--
-- La entidad Categoria ya existe en el proyecto; esta instrucción también
-- protege instalaciones donde la tabla todavía no se hubiera creado.
CREATE TABLE IF NOT EXISTS categorias (
    id BIGINT NOT NULL AUTO_INCREMENT,
    nombre VARCHAR(50) NOT NULL,
    descripcion VARCHAR(150) NULL,
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Crear las categorías que todavía no existan a partir de los textos actuales.
-- Se agrupan por nombre normalizado para evitar insertar el mismo nombre
-- varias veces por diferencias de mayúsculas/minúsculas o espacios.
INSERT INTO categorias (nombre)
SELECT MIN(TRIM(p.categoria)) AS nombre
FROM productos p
WHERE p.categoria IS NOT NULL
  AND TRIM(p.categoria) <> ''
  AND NOT EXISTS (
      SELECT 1
      FROM categorias c
      WHERE LOWER(TRIM(c.nombre)) = LOWER(TRIM(p.categoria))
  )
GROUP BY LOWER(TRIM(p.categoria));

-- Agregar categoria_id solo si todavía no existe.
SET @columna_categoria_id_existe = (
    SELECT COUNT(*)
    FROM information_schema.columns
    WHERE table_schema = DATABASE()
      AND table_name = 'productos'
      AND column_name = 'categoria_id'
);

SET @sql_agregar_categoria_id = IF(
    @columna_categoria_id_existe = 0,
    'ALTER TABLE productos ADD COLUMN categoria_id BIGINT NULL',
    'SELECT ''La columna productos.categoria_id ya existe'' AS mensaje'
);

PREPARE stmt_categoria_id FROM @sql_agregar_categoria_id;
EXECUTE stmt_categoria_id;
DEALLOCATE PREPARE stmt_categoria_id;

-- Relacionar cada producto con la categoría cuyo nombre coincide con el texto
-- anterior. No se inventa una categoría para valores NULL o vacíos.
UPDATE productos p
JOIN categorias c
  ON LOWER(TRIM(c.nombre)) = LOWER(TRIM(p.categoria))
SET p.categoria_id = c.id
WHERE p.categoria_id IS NULL
  AND p.categoria IS NOT NULL
  AND TRIM(p.categoria) <> '';

-- CONTROL OBLIGATORIO:
-- Esta consulta debe devolver 0 filas antes de ejecutar el script 02.
-- Si devuelve productos, asígnales manualmente una categoría válida.
SELECT p.id, p.nombre, p.categoria, p.categoria_id
FROM productos p
WHERE p.categoria_id IS NULL;

-- Verificación de la asignación.
SELECT p.id, p.nombre, p.categoria AS categoria_anterior,
       p.categoria_id, c.nombre AS categoria_relacionada
FROM productos p
LEFT JOIN categorias c ON c.id = p.categoria_id
ORDER BY p.id;
