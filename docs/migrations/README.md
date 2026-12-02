# Migración Producto–Categoría

La versión anterior almacenaba el nombre de la categoría en `productos.categoria`.
La nueva versión utiliza `productos.categoria_id` como clave foránea a `categorias.id`.

## Base de datos existente (MySQL)

Antes de arrancar la versión nueva de la aplicación:

1. Realiza un backup de la base de datos.
2. Ejecuta `00-verificar-datos-previos.sql`.
3. Si la primera consulta devuelve categorías duplicadas por nombre normalizado, resuélvelas antes de continuar.
4. Si la segunda consulta devuelve productos con categoría `NULL` o vacía, asigna manualmente una categoría válida a cada uno. No inventes una categoría por defecto.
5. Ejecuta `01-migrar-categoria-texto-a-id.sql`.
6. Revisa la consulta final de productos sin categoría. Debe devolver cero filas.
7. Solo si el resultado es cero, ejecuta `02-aplicar-fk-producto-categoria.sql`.
8. Verifica con `SHOW CREATE TABLE productos` que exista `fk_productos_categoria`.
9. Recién entonces inicia la nueva versión del backend.

Los scripts conservan la columna antigua `productos.categoria` como respaldo. No se elimina automáticamente para evitar pérdida prematura de datos. Después de validar la aplicación y contar con un backup, esa columna antigua puede retirarse en una migración posterior.

Los scripts `01` y `02` deben ejecutarse en ese orden. No ejecutes el script `02` si quedan productos con `categoria_id IS NULL`.

## Base de datos nueva

No se ejecutan estos scripts manuales. Hibernate crea `categorias` y `productos` con la relación nueva, y `DatosIniciales` registra primero las categorías y luego los productos de ejemplo.

## Comprobación

```sql
SELECT p.id, p.nombre, p.categoria_id, c.nombre AS categoria
FROM productos p
JOIN categorias c ON c.id = p.categoria_id
ORDER BY p.id;
```
