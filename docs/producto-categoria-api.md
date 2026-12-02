# API de Productos: relación con Categorías

## Registrar producto

El cliente envía el identificador de una categoría que ya existe. No envía el nombre de la categoría como texto libre.

`POST /api/productos`

```json
{
  "nombre": "Pan de molde",
  "categoriaId": 3,
  "precio": 8.90,
  "stock": 25
}
```

- `201 Created`: producto registrado.
- `400 Bad Request`: falta `categoriaId` o los datos del producto son inválidos.
- `404 Not Found`: el `categoriaId` enviado no existe.

## Actualizar producto

`PUT /api/productos/{id}`

```json
{
  "nombre": "Pan integral",
  "categoriaId": 3,
  "precio": 9.50,
  "stock": 30
}
```

También se valida la existencia de la categoría. Si no existe, la API devuelve `404`.

## Respuesta de producto

Se conserva `categoria` como nombre legible y se agrega `categoriaId` para identificar la relación:

```json
{
  "id": 12,
  "nombre": "Pan de molde",
  "categoriaId": 3,
  "categoria": "Panadería",
  "precio": 8.90,
  "stock": 25
}
```

## Eliminar categoría

`DELETE /api/categorias/{id}`

- `204 No Content`: categoría eliminada si no tiene productos asociados.
- `404 Not Found`: categoría inexistente.
- `409 Conflict`: categoría con uno o más productos asociados.

La regla se valida en el servicio y también queda protegida por la clave foránea de MySQL (`fk_productos_categoria`).
