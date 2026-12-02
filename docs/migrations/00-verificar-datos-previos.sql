-- Ejecutar primero, antes de modificar el esquema.
-- Si la primera consulta devuelve filas, resolver los nombres duplicados
-- antes de continuar con la migración.
SELECT LOWER(TRIM(nombre)) AS nombre_normalizado, COUNT(*) AS cantidad
FROM categorias
GROUP BY LOWER(TRIM(nombre))
HAVING COUNT(*) > 1;

-- Los productos con categoria NULL o vacía necesitan asignación manual.
-- No se les asignará una categoría inventada.
SELECT id, nombre, categoria
FROM productos
WHERE categoria IS NULL OR TRIM(categoria) = '';

-- Resumen de valores de categoría usados actualmente por los productos.
SELECT TRIM(categoria) AS categoria_actual, COUNT(*) AS productos
FROM productos
GROUP BY TRIM(categoria)
ORDER BY categoria_actual;
