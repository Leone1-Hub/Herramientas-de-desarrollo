-- Aplicar la restricción NOT NULL y la clave foránea de Producto a Categoría.
-- Ejecutar únicamente después de 01-migrar-categoria-texto-a-id.sql.
--
-- IMPORTANTE: antes de continuar, confirma que esta consulta devuelve 0.
SELECT COUNT(*) AS productos_sin_categoria
FROM productos
WHERE categoria_id IS NULL;

-- Si el resultado anterior es 0, continúa con las siguientes instrucciones.
-- Si es mayor que 0, detente y asigna categoría a esos productos.

ALTER TABLE productos
    MODIFY COLUMN categoria_id BIGINT NOT NULL;

-- Crear índice si todavía no existe.
SET @indice_categoria_id_existe = (
    SELECT COUNT(*)
    FROM information_schema.statistics
    WHERE table_schema = DATABASE()
      AND table_name = 'productos'
      AND index_name = 'idx_productos_categoria_id'
);

SET @sql_indice_categoria_id = IF(
    @indice_categoria_id_existe = 0,
    'CREATE INDEX idx_productos_categoria_id ON productos (categoria_id)',
    'SELECT ''El índice idx_productos_categoria_id ya existe'' AS mensaje'
);

PREPARE stmt_indice_categoria_id FROM @sql_indice_categoria_id;
EXECUTE stmt_indice_categoria_id;
DEALLOCATE PREPARE stmt_indice_categoria_id;

-- Crear la FK si todavía no existe.
SET @fk_categoria_existe = (
    SELECT COUNT(*)
    FROM information_schema.referential_constraints
    WHERE constraint_schema = DATABASE()
      AND table_name = 'productos'
      AND constraint_name = 'fk_productos_categoria'
);

SET @sql_fk_categoria = IF(
    @fk_categoria_existe = 0,
    'ALTER TABLE productos
       ADD CONSTRAINT fk_productos_categoria
       FOREIGN KEY (categoria_id) REFERENCES categorias(id)
       ON UPDATE RESTRICT ON DELETE RESTRICT',
    'SELECT ''La FK fk_productos_categoria ya existe'' AS mensaje'
);

PREPARE stmt_fk_categoria FROM @sql_fk_categoria;
EXECUTE stmt_fk_categoria;
DEALLOCATE PREPARE stmt_fk_categoria;

-- Verificación final: debe mostrar categoria_id y la FK.
SHOW CREATE TABLE productos;
