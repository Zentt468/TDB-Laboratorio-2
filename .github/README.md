# Laboratorio 2 · Grupo 4: 


## Cómo ejecutarlo

```bash
docker compose up --build
```

- **Backend:** el `--build` es necesario la primera vez, porque se agregaron clases Java.
- **Base de datos:** se usa la imagen `postgis/postgis:15-3.4-alpine`, con la misma versión 15 de PostgreSQL, así que el volumen de datos existente sigue sirviendo.
- **Scripts SQL:** al arrancar, el backend ejecuta los scripts del Laboratorio 1 y después los nuevos:

  | Etapa | Archivos (en orden) |
  |-------|---------------------|
  | Estructura | `schema.sql` → `procedures.sql` → **`schema_postgis.sql`** → **`procedures_postgis.sql`** |
  | Datos | `data.sql` → **`data_postgis.sql`** |
- **Frontend:** http://localhost:5173, con la nueva opción **"Buscar en mapa"** en la barra superior. Leaflet, la librería de mapas, se carga desde un CDN, así que no hay dependencias npm nuevas.

## Usuarios de prueba

Son los mismos usuarios de Keycloak del Laboratorio 1. Se ingresa con el botón **"Iniciar sesión"**.

| Usuario | Correo | Contraseña | Rol | Para probar en el Laboratorio 2 |
|---------|--------|------------|-----|---------------------------------|
| admin | admin@mish.cl | admin | ROLE_ADMIN | Presión turística, refrescar la vista materializada, recalcular distancias |
| juan | juan@mish.cl | 1234567 | ROLE_ANFITRION | Publicar con ubicación (zonificación), precio sugerido, presión turística |
| maria | maria@mish.cl | 12345678 | ROLE_ANFITRION | Publicar con ubicación (zonificación), precio sugerido, presión turística |
| cristobal | cristobal@mish.cl | 12345 | ROLE_ANFITRION | Publicar con ubicación (zonificación), precio sugerido, presión turística |
| diego | diego@mish.cl | 123456 | ROLE_HUESPED | Buscar en el mapa por radio y fechas, y reservar |
| carla | carla@mish.cl | 1234 | ROLE_HUESPED | Buscar en el mapa por radio y fechas, y reservar |

## Requerimientos del Grupo 4

| Requerimiento | Implementación |
|---------------|----------------|
| **Componente espacial** | `alojamiento.ubicacion` (POINT, columna nueva), `punto_interes.ubicacion` (POINT), `barrio.geom` y `zona_restringida.geom` (POLYGON). SRID 4326 |
| **Índices GIST** | Sobre todas las columnas espaciales y sobre `(ubicacion::geography)`, para que `ST_DWithin` y `ST_Distance` en metros usen el índice (`schema_postgis.sql`) |
| **GeoJSON** | La API entrega GeoJSON armado en PostgreSQL (`json_build_object` + `ST_AsGeoJSON`) y recibe GeoJSON al crear zonas restringidas (`ST_GeomFromGeoJSON`) |
| **Tarea PostGIS:** búsqueda por punto + radio + fechas, ordenada por distancia | `GET /api/alojamientos/cercanos`. Usa `ST_DWithin` en metros, descarta las reservas que se cruzan (operador `&&` de `daterange`, igual que la búsqueda por ciudad del Lab 1) y ordena por `ST_Distance` |
| **Trigger de zonificación municipal** | `trg_zonificacion_municipal`. Si un alojamiento ACTIVO queda dentro de una `zona_restringida` (`ST_Contains`), hace `RAISE EXCEPTION` y la API responde 400 con el mensaje |
| **Procedimiento almacenado:** distancia al punto de interés más cercano de cada categoría | `sp_calcular_distancias_poi(id)`. Usa el operador KNN `<->` y `ST_Distance`, y guarda el resultado en `distancia_poi`. Se ejecuta solo con los triggers `trg_distancias_alojamiento` (al crear o mover un alojamiento) y `trg_distancias_poi` (al cambiar los POI). Se muestra en la ficha del mapa |
| **Precio sugerido por ubicación** | Función `fn_precio_sugerido(tipo, capacidad, lon, lat, excluir_id)`: promedio, mínimo y máximo de los alojamientos ACTIVOS del mismo tipo y capacidad a 1 km o menos (`ST_DWithin` sobre `geography`). Se usa en el formulario "Publicar propiedad" |
| **Vista materializada "Presión Turística por Barrio"** | `mv_presion_turistica_barrio`: por barrio y mes entrega los alojamientos activos (`ST_Contains`), las noches reservadas (`generate_series` reparte cada reserva noche a noche) y el % de ocupación. Pantalla "Presión turística" |

## Endpoints nuevos

Las rutas `GET /api/alojamientos/**` ya eran públicas. Se agregó `GET /api/geo/**` como pública en `SecurityConfig`. Las rutas con rol se protegen con `@PreAuthorize`.

| Método | Ruta | Acceso | Descripción |
|--------|------|--------|-------------|
| GET | `/api/alojamientos/cercanos?lat&lon&radio&fechaInicio&fechaFin&huespedes&tipo` | Público | **Búsqueda por radio y fechas** (GeoJSON, ordenado por distancia) |
| GET | `/api/alojamientos/geojson` | Público | Alojamientos con ubicación (GeoJSON) |
| GET | `/api/alojamientos/{id}/distancias` | Público | Distancias al metro, la playa y el museo más cercanos |
| POST | `/api/alojamientos/{id}/distancias/recalcular` | Dueño o Admin | `CALL sp_calcular_distancias_poi(id)` |
| GET | `/api/alojamientos/precio-sugerido?tipo&capacidad&lat&lon` | Anfitrión, Admin | **Precio sugerido** |
| POST | `/api/alojamientos/con-ubicacion` | Anfitrión, Admin | Publicar con ubicación (**trigger de zonificación**) |
| PUT | `/api/alojamientos/{id}/ubicacion` | Dueño o Admin | Cambiar la ubicación `{ "lat": .., "lon": .. }` |
| GET | `/api/geo/puntos-interes?categoria=` | Público | Puntos de interés (GeoJSON) |
| POST | `/api/geo/puntos-interes` | Admin | Crear un POI `{nombre, categoria, lat, lon}` (recalcula las distancias por trigger) |
| GET | `/api/geo/barrios` | Público | Polígonos de barrios (GeoJSON) |
| GET | `/api/geo/zonas-restringidas` | Público | Zonas restringidas (GeoJSON) |
| POST | `/api/geo/zonas-restringidas` | Admin | Crear una zona: el cuerpo es un **GeoJSON Feature** Polygon con `properties.nombre/comuna/normativa` |
| GET | `/api/geo/presion-turistica?mes=AAAA-MM` | Anfitrión, Admin | **Vista materializada** (GeoJSON) |
| GET | `/api/geo/presion-turistica/meses` | Anfitrión, Admin | Meses disponibles |
| POST | `/api/geo/presion-turistica/refrescar` | Admin | `REFRESH MATERIALIZED VIEW` |
| POST | `/api/geo/distancias/recalcular` | Admin | `CALL sp_calcular_distancias_todos()` |


## Archivos

**Nuevos:**

| Capa | Archivos |
|------|----------|
| SQL | `demo/src/main/resources/schema_postgis.sql`, `procedures_postgis.sql`, `data_postgis.sql` |
| Backend | `Controller/AlojamientoGeoController.java`, `Controller/GeoController.java`, `Service/GeoService.java`, `Repository/GeoRepository.java`, `Repository/RowMapper/DistanciaPoiRowMapper.java`, `Repository/RowMapper/PrecioSugeridoRowMapper.java`, `DTO/AlojamientoUbicacionDTO.java`, `DTO/DistanciaPoiDTO.java`, `DTO/PrecioSugeridoDTO.java`, `DTO/PuntoInteresDTO.java`, `DTO/UbicacionDTO.java` |
| Frontend | `services/geoService.js`, `components/MapaSelector.jsx`, `pages/BuscarMapaPage.jsx`, `pages/PresionTuristicaPage.jsx` |

**Archivos existentes:**

| Archivo | Cambio |
|---------|--------|
| `docker-compose.yml` | Imagen `postgres:15-alpine` → `postgis/postgis:15-3.4-alpine` |
| `application.properties` | Se agregan los 3 scripts nuevos a `schema-locations` y `data-locations` |
| `SecurityConfig.java` | Una línea: `GET /api/geo/**` pública |
| `frontend/index.html` | Carga Leaflet (CSS y JS) |
| `App.jsx` | Imports, vistas `mapa` y `presion`, y si el formulario trae ubicación se publica con `/con-ubicacion` |
| `Navbar.jsx` | Botones "Buscar en mapa" (todos) y "Presión turística" (anfitrión y admin) |
| `PublicarAlojamientoPage.jsx` | Mapa para elegir la ubicación, campos lat/lon y botón "Sugerir precio" |


