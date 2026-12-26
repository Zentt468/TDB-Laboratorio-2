# Laboratorio 2 · Grupo 4: Plataforma de Arriendo de Alojamientos Turísticos

---

## 1. Arquitectura y tecnologías

```
┌────────────────────┐   HTTP + JSON / GeoJSON   ┌──────────────────────────────────────────────┐   JDBC (SQL)   ┌─────────────────────┐
│  Frontend          │  ───────────────────────► │  Backend API REST (Spring Boot 3, Java 17)   │ ─────────────► │ PostgreSQL 16       │
│  HTML + CSS +      │  Authorization: Bearer JWT│                                              │                │ + PostGIS 3         │
│  JavaScript puro   │ ◄───────────────────────  │  Filtros: CORS → JwtFiltro · @PreAuthorize   │ ◄───────────── │                     │
│  + Leaflet (mapas) │                           │  Controlador → Servicio → Repositorio        │                │ triggers,           │
└────────────────────┘                           └──────────────────────────────────────────────┘                │ procedimientos,     │
                                                                                                                 │ vista materializada │
                                                                                                                 └─────────────────────┘
```

| Capa | Tecnología | Detalle |
|------|------------|---------|
| Base de datos | PostgreSQL 16 + PostGIS 3.4 + pgcrypto | SRID 4326 (WGS84). Índices **GIST** en todas las columnas espaciales. Contraseñas con bcrypt (`crypt`). |
| Backend | Java 17, Spring Boot 3.3 (Web + Security + JDBC) | Controladores con `@RestController`, `@GetMapping`, `@PreAuthorize` y `ResponseEntity`. **Sin ORM**: no se usa JPA ni Hibernate. Todas las consultas están escritas en SQL con `PreparedStatement` sobre el `DataSource` de Spring. |
| Seguridad | Spring Security + JWT HS256 (firmado con `javax.crypto.Mac`) | `JwtFiltro` (middleware, `OncePerRequestFilter`) valida el token y registra el rol como `ROLE_<rol>`. Cada endpoint declara quién puede usarlo con `@PreAuthorize("hasAnyRole(...)")` (RBAC). |
| Frontend | HTML + CSS + JavaScript sin frameworks (Vanilla JS) + Leaflet 1.9 | Consume la API con `fetch` y dibuja el GeoJSON en mapas de OpenStreetMap. |
| Despliegue | Docker Compose (opcional) | Tres servicios: `db`, `backend` y `frontend` (nginx). |

**Capas del backend (arquitectura multicapa):**

- **Controladores** (`controladores/`): definen las rutas con `@GetMapping`/`@PostMapping`, exigen el rol con `@PreAuthorize`, reciben los datos con `@PathVariable`, `@RequestParam` y `@RequestBody` (entidades), y responden con `ResponseEntity`.
- **Entidades** (`entidades/`): clases con los datos que llegan en el cuerpo de las peticiones (ej. `AlojamientoEntity`, `ReservaEntity`).
- **Servicios** (`servicios/`): validan los datos y los permisos de negocio (por ejemplo, "solo el dueño edita su alojamiento").
- **Repositorios** (`repositorios/`): ejecutan el SQL con JDBC y transforman las filas en JSON o GeoJSON.
- **Base de datos**: las reglas críticas viven en triggers y procedimientos, así que se cumplen aunque alguien inserte datos sin pasar por la API.
- **Manejo de errores**: cada endpoint tiene su propio `try/catch` y responde con `ResponseEntity.status(...).body(mensaje)`. Los servicios lanzan excepciones estándar de Java y el controlador las traduce.

**Roles (RBAC):**

| Rol | Puede |
|-----|-------|
| *(sin sesión)* | Buscar alojamientos, ver fichas, reseñas, puntos de interés, barrios y zonas restringidas |
| `HUESPED` | Lo anterior + reservar, pagar, cancelar sus reservas y reseñar estadías terminadas |
| `ANFITRION` | Publicar, editar y desactivar **sus** alojamientos, tarifas de temporada, bloqueos de fechas, precio sugerido, ver las reservas de sus alojamientos y el mapa de presión turística |
| `ADMIN` | Todo lo anterior sobre cualquier alojamiento + crear puntos de interés y zonas restringidas, refrescar la vista materializada y recalcular distancias |

---

## 2. Manual de instalación y despliegue

**Requisitos:** Docker Desktop (Windows o Mac) o Docker Engine con el plugin Compose (Linux). Los puertos **5433, 8080 y 5500** deben estar libres.

```bash
# 1. Clonar el repositorio y entrar a la carpeta
git clone <URL_DEL_REPOSITORIO>
cd <carpeta-del-repositorio>

# 2. Construir y levantar los 3 servicios
docker compose up --build
```

La primera vez tarda unos minutos, porque descarga las imágenes y compila el backend con Maven. Sabrás que está listo cuando aparezca en la consola:

```
backend-1  | API escuchando en http://localhost:8080/api
```

3. Abre **http://localhost:5500** en el navegador.
4. Opcionalmente, comprueba la API en **http://localhost:8080/api**, que responde `{"estado":"funcionando", ...}`.

- Para detener todo: `Ctrl + C` y luego `docker compose down`.
- Para **reiniciar la base de datos desde cero**: `docker compose down -v` y luego `docker compose up --build`. El script SQL solo se ejecuta cuando el volumen de datos está vacío.
- Si quieres conectarte a la base con pgAdmin o DBeaver: host `localhost`, puerto **5433**, base `alojamientos`, usuario `postgres`, contraseña `postgres`.


---

## 3. Usuarios de prueba

Todos usan la contraseña **`clave123`**.

| Email | Rol | Para probar |
|-------|-----|-------------|
| `admin@alojamientos.cl` | ADMIN | Panel de administración en "Presión turística" |
| `carolina@alojamientos.cl` | ANFITRION | Dueña de 8 alojamientos |
| `pedro@alojamientos.cl` | ANFITRION | Dueño de 7 alojamientos |
| `ana@alojamientos.cl` | HUESPED | Tiene reservas pasadas, futuras y pendientes de pago |
| `diego@alojamientos.cl` | HUESPED | Tiene reservas pasadas y futuras |

Los datos de prueba están en **Viña del Mar y Valparaíso**: 7 barrios, 2 zonas restringidas, 15 puntos de interés (metro, playa y museo), 15 alojamientos y 16 reservas. Las fechas de las reservas se calculan a partir del día en que se ejecuta el script (`CURRENT_DATE ± n`), así que el script funciona en cualquier fecha.

---

## 4. Documentación de la API

**URL base:** `http://localhost:8080/api`

### Resumen de endpoints

| Método | Ruta | Acceso | Descripción |
|--------|------|--------|-------------|
| POST | `/auth/registro` | Pública | Crear cuenta (`HUESPED` o `ANFITRION`) |
| POST | `/auth/login` | Pública | Obtener token JWT |
| GET | `/auth/perfil` | Con sesión | Datos del usuario |
| GET | `/alojamientos` | Pública | Todos los activos (GeoJSON) |
| GET | `/alojamientos/buscar` | Pública | **Búsqueda por punto, radio y fechas** (GeoJSON) |
| GET | `/alojamientos/{id}` | Pública | Ficha con distancias a POI, tarifas y fechas ocupadas |
| GET | `/alojamientos/{id}/resenas` | Pública | Reseñas |
| GET | `/alojamientos/mios` | ANFITRION, ADMIN | Mis alojamientos |
| POST | `/alojamientos` | ANFITRION, ADMIN | Publicar (pasa por el trigger de zonificación) |
| PUT | `/alojamientos/{id}` | Dueño o ADMIN | Editar |
| DELETE | `/alojamientos/{id}` | Dueño o ADMIN | Desactivar |
| POST | `/alojamientos/{id}/tarifas` | Dueño o ADMIN | Tarifa de temporada |
| POST | `/alojamientos/{id}/bloqueos` | Dueño o ADMIN | Bloquear fechas |
| POST | `/alojamientos/{id}/distancias` | Dueño o ADMIN | Ejecuta `CALL sp_calcular_distancias_poi(id)` |
| GET | `/alojamientos/precio-sugerido` | ANFITRION, ADMIN | **Precio sugerido** |
| GET | `/reservas` | Con sesión | Huésped: las suyas · Anfitrión: las de sus alojamientos · Admin: todas |
| POST | `/reservas` | HUESPED | Crear reserva |
| GET | `/reservas/{id}` | Participantes o ADMIN | Detalle |
| PUT | `/reservas/{id}/cancelar` | Participantes o ADMIN | Cancelar |
| POST | `/reservas/{id}/pagar` | HUESPED dueño | Pagar (transacción) |
| POST | `/reservas/{id}/resena` | HUESPED dueño | Reseñar |
| GET | `/categorias` | Pública | Categorías de POI |
| GET | `/puntos-interes?categoria=PLAYA` | Pública | POI (GeoJSON) |
| POST | `/puntos-interes` | ADMIN | Crear POI (recalcula las distancias por trigger) |
| GET | `/barrios` | Pública | Polígonos de barrios (GeoJSON) |
| GET | `/zonas-restringidas` | Pública | Polígonos restringidos (GeoJSON) |
| POST | `/zonas-restringidas` | ADMIN | Crear zona (`geometria` en GeoJSON Polygon) |
| GET | `/mapa/meses` | ANFITRION, ADMIN | Meses disponibles en la vista materializada |
| GET | `/mapa/presion-turistica?mes=AAAA-MM` | ANFITRION, ADMIN | **Presión turística** (GeoJSON) |
| POST | `/admin/refrescar-vista` | ADMIN | `REFRESH MATERIALIZED VIEW` |
| POST | `/admin/recalcular-distancias` | ADMIN | `CALL sp_calcular_distancias_todos()` |
| POST | `/admin/completar-reservas` | ADMIN | Marca como `COMPLETADA` las reservas confirmadas que ya terminaron |

