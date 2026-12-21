# Laboratorio 2 · Grupo 4: Plataforma de Arriendo de Alojamientos Turísticos

**Taller de Base de Datos 2-2026 · USACH**

Es un marketplace donde los **anfitriones** publican alojamientos (departamentos, cabañas y casas) y los **huéspedes** los buscan en un mapa, los reservan, pagan y dejan reseñas. El sistema usa **PostgreSQL + PostGIS** para la parte espacial: búsqueda por radio, zonificación municipal, distancias a puntos de interés, precio sugerido por ubicación y un mapa de presión turística por barrio.

---

## Índice

1. [Arquitectura y tecnologías](#1-arquitectura-y-tecnologías)
2. [Estructura del repositorio](#2-estructura-del-repositorio)
3. [Manual de instalación y despliegue](#3-manual-de-instalación-y-despliegue)
4. [Usuarios de prueba](#4-usuarios-de-prueba)
5. [Requerimientos del Grupo 4: dónde está cada uno](#5-requerimientos-del-grupo-4-dónde-está-cada-uno)
6. [Modelo de datos](#6-modelo-de-datos)
7. [Documentación de la API](#7-documentación-de-la-api)
8. [Solución de problemas](#8-solución-de-problemas)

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
- **Manejo de errores**: cada endpoint tiene su propio `try/catch` y responde con `ResponseEntity.status(...).body(mensaje)`. Los servicios lanzan excepciones estándar de Java y el controlador las traduce así:

  | Excepción | Respuesta |
  |-----------|-----------|
  | `IllegalArgumentException` (dato inválido) | 400 BAD_REQUEST |
  | `SQLException` (ej. `RAISE EXCEPTION` de un trigger) | 400 con el mensaje del trigger (`UtilJdbc.mensajeError`) |
  | `SecurityException` (el recurso no es tuyo) | 403 FORBIDDEN |
  | `NoSuchElementException` / `Optional` vacío | 404 NOT_FOUND |
  | `IllegalStateException` (ej. pagar una reserva ya pagada) | 409 CONFLICT |

  `errores/ManejadorErrores` (`@RestControllerAdvice`) solo atrapa lo que ocurre **antes** de entrar al método, como el rechazo de `@PreAuthorize` (401/403), un JSON mal escrito o una ruta inexistente.

**Roles (RBAC):**

| Rol | Puede |
|-----|-------|
| *(sin sesión)* | Buscar alojamientos, ver fichas, reseñas, puntos de interés, barrios y zonas restringidas |
| `HUESPED` | Lo anterior + reservar, pagar, cancelar sus reservas y reseñar estadías terminadas |
| `ANFITRION` | Publicar, editar y desactivar **sus** alojamientos, tarifas de temporada, bloqueos de fechas, precio sugerido, ver las reservas de sus alojamientos y el mapa de presión turística |
| `ADMIN` | Todo lo anterior sobre cualquier alojamiento + crear puntos de interés y zonas restringidas, refrescar la vista materializada y recalcular distancias |

---

## 2. Estructura del repositorio

```
.
├── README.md
├── docker-compose.yml
├── database/
│   └── script.sql                 ← tablas, índices, funciones, procedimientos, triggers, vista materializada y seeders
├── backend/
│   ├── pom.xml
│   ├── Dockerfile
│   ├── .env.example
│   └── src/main/
│       ├── resources/application.properties   ← configuración (lee variables de entorno)
│       └── java/cl/usach/tbd/alojamientos/
│       ├── AlojamientosApplication.java  ← punto de entrada (Spring Boot)
│       ├── config/SecurityConfig.java    ← Spring Security: CORS, sin sesiones, JwtFiltro, @PreAuthorize
│       ├── seguridad/             ← JwtUtil, JwtFiltro (middleware), UsuarioToken
│       ├── controladores/         ← Auth, Alojamiento, Reserva, Geo, Admin, Inicio (@RestController)
│       ├── entidades/             ← AlojamientoEntity, ReservaEntity, UsuarioEntity, ...
│       ├── errores/               ← ApiException y ManejadorErrores (@RestControllerAdvice)
│       ├── util/                  ← UtilJdbc (filas → Map / GeoJSON) y Validar
│       ├── servicios/             ← reglas de negocio y validaciones
│       └── repositorios/          ← SQL puro con PreparedStatement
├── frontend/
│   ├── index.html
│   ├── css/estilos.css
│   └── js/
│       ├── config.js              ← URL de la API
│       ├── api.js                 ← fetch + token JWT
│       └── app.js                 ← lógica de las pantallas y los mapas
└── presentacion/
    └── Presentacion_Grupo4.pptx
```

---

## 3. Manual de instalación y despliegue

Hay dos formas de instalarlo. **Basta con una de las dos.**

### Opción A: con Docker (recomendada)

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

### Opción B: instalación manual (sin Docker)

**Requisitos:**

| Software | Versión | Verificar con |
|----------|---------|---------------|
| Java JDK | 17 o superior | `java -version` |
| Maven | 3.8 o superior | `mvn -v` |
| PostgreSQL | 14 o superior | `psql --version` |
| PostGIS | 3.x para tu versión de PostgreSQL | Windows: *Stack Builder → Spatial Extensions → PostGIS*. Ubuntu: `sudo apt install postgresql-16-postgis-3`. Mac: Postgres.app ya lo incluye |
| Python 3 *(solo para servir el frontend)* | cualquiera | `python --version` |

#### Paso 1: crear la base de datos

```bash
# Crear la base (te pedirá la contraseña del usuario postgres)
createdb -U postgres alojamientos

# Ejecutar el script (crea todo e inserta los datos de prueba)
psql -U postgres -d alojamientos -f database/script.sql
```

> **Windows:** si `psql` no se reconoce, usa la ruta completa, por ejemplo `"C:\Program Files\PostgreSQL\16\bin\psql.exe"`. También puedes crear la base `alojamientos` en pgAdmin, abrir el **Query Tool**, cargar `database/script.sql` y ejecutarlo con F5.

Para comprobar que funcionó:
```bash
psql -U postgres -d alojamientos -c "SELECT COUNT(*) FROM alojamiento;"   # debe mostrar 15
```

#### Paso 2: configurar y ejecutar el backend

El backend lee su configuración desde **variables de entorno**. Los valores por defecto están en `backend/src/main/resources/application.properties` y en `backend/.env.example`. Si tu PostgreSQL usa el usuario `postgres` con la contraseña `postgres` en el puerto 5432, **puedes saltarte la configuración**. Si no, define las variables:

Linux / Mac:
```bash
export DB_URL=jdbc:postgresql://localhost:5432/alojamientos
export DB_USER=postgres
export DB_PASSWORD=tu_contraseña
export JWT_SECRET=una-clave-larga-y-secreta
```

Windows (PowerShell):
```powershell
$env:DB_URL="jdbc:postgresql://localhost:5432/alojamientos"
$env:DB_USER="postgres"
$env:DB_PASSWORD="tu_contraseña"
$env:JWT_SECRET="una-clave-larga-y-secreta"
```

Luego compila y ejecuta, **en la misma terminal** donde definiste las variables:
```bash
cd backend
mvn package
java -jar target/alojamientos-api.jar
```

Debe aparecer `API escuchando en http://localhost:8080/api`.

| Variable | Por defecto | Descripción |
|----------|-------------|-------------|
| `DB_URL` | `jdbc:postgresql://localhost:5432/alojamientos` | URL JDBC |
| `DB_USER` | `postgres` | Usuario de la base de datos |
| `DB_PASSWORD` | `postgres` | Contraseña de la base de datos |
| `JWT_SECRET` | *(clave de desarrollo)* | Clave para firmar los tokens |
| `JWT_HORAS` | `8` | Duración del token, en horas |
| `PORT` | `8080` | Puerto de la API |

#### Paso 3: ejecutar el frontend

En **otra terminal**:
```bash
cd frontend
python -m http.server 5500        # en Linux/Mac puede ser python3
```

Abre **http://localhost:5500**. También puedes usar la extensión *Live Server* de VS Code, en cuyo caso la URL será la que indique la extensión.

> Si el backend corre en otro puerto o en otra máquina, cambia la URL en `frontend/js/config.js`.

---

## 4. Usuarios de prueba

Todos usan la contraseña **`clave123`**.

| Email | Rol | Para probar |
|-------|-----|-------------|
| `admin@alojamientos.cl` | ADMIN | Panel de administración en "Presión turística" |
| `carolina@alojamientos.cl` | ANFITRION | Dueña de 8 alojamientos |
| `pedro@alojamientos.cl` | ANFITRION | Dueño de 7 alojamientos |
| `ana@alojamientos.cl` | HUESPED | Tiene reservas pasadas, futuras y pendientes de pago |
| `diego@alojamientos.cl` | HUESPED | Tiene reservas pasadas y futuras |

Los datos de prueba están en **Viña del Mar y Valparaíso**: 7 barrios, 2 zonas restringidas, 15 puntos de interés (metro, playa y museo), 15 alojamientos y 16 reservas. Las fechas de las reservas se calculan a partir del día en que se ejecuta el script (`CURRENT_DATE ± n`), así que el script funciona en cualquier fecha.

**Recorrido sugerido para la demo:**
1. Sin iniciar sesión, en **Buscar**, haz clic cerca de la Plaza Vergara y busca con un radio de 2000 m. Los resultados salen ordenados por distancia. Al cambiar las fechas a otras que choquen con una reserva, ese alojamiento desaparece de la lista.
2. Abre un resultado: la ficha muestra la distancia al metro, la playa y el museo más cercanos (las calculó el procedimiento almacenado).
3. Inicia sesión como `ana@…`, reserva y paga en la pestaña **Reservas**.
4. Inicia sesión como `carolina@…`, ve a **Mis alojamientos** y haz clic dentro del cuadro rojo de Cerro Alegre: al publicar, **el trigger lo rechaza**. Haz clic fuera del cuadro y usa **Sugerir precio**.
5. En **Presión turística** elige un mes para ver el mapa de coropletas por barrio.

---

## 5. Requerimientos del Grupo 4: dónde está cada uno

| # | Requerimiento | Implementación |
|---|---------------|----------------|
| — | **Componente espacial** | Tablas `alojamiento.ubicacion` (POINT), `punto_interes.ubicacion` (POINT), `barrio.geom` (POLYGON) y `zona_restringida.geom` (POLYGON), todas en SRID 4326 |
| — | **Índices GIST** | `idx_*_geom` y `idx_*_ubicacion` sobre las geometrías, más índices GIST funcionales sobre `(ubicacion::geography)` para que `ST_DWithin` y `ST_Distance` en metros usen el índice. Se verificó con `EXPLAIN` (`Index Scan using idx_alojamiento_ubicacion_geog`). Como hay pocos datos de prueba, PostgreSQL prefiere recorrer la tabla completa; para ver el índice hay que ejecutar antes `SET enable_seqscan = off;` |
| 1 | **Tarea PostGIS:** búsqueda por punto + radio + fechas, ordenada por distancia (`ST_DWithin`) | `GET /api/alojamientos/buscar` → `AlojamientoRepositorio.buscarDisponibles()`. Usa `ST_DWithin(geography, geography, radio)`, descarta reservas y bloqueos que se cruzan con las fechas (`NOT EXISTS`) y ordena por `ST_Distance`. Responde un **GeoJSON FeatureCollection** |
| 2 | **Trigger de zonificación municipal** | `trg_a_zonificacion_municipal` → función `fn_trg_zonificacion_municipal()`. Es `BEFORE INSERT OR UPDATE OF ubicacion, estado`: si un alojamiento `ACTIVO` queda dentro de una `zona_restringida` (`ST_Contains`), lanza `RAISE EXCEPTION` y la API responde **400** con el mensaje del trigger |
| 3 | **Procedimiento almacenado:** distancia al POI más cercano de cada categoría | `PROCEDURE sp_calcular_distancias_poi(alojamiento_id)`. Recorre cada categoría, encuentra el punto más cercano con el operador KNN `<->` (usa el índice GIST), calcula `ST_Distance` en metros y lo guarda en la tabla `distancia_poi`. Se ejecuta **automáticamente** con el trigger `trg_distancias_alojamiento` al crear o mover un alojamiento, y con `trg_distancias_poi` al cambiar los POI (que llama a `sp_calcular_distancias_todos()`). También se puede ejecutar con `POST /api/alojamientos/{id}/distancias`. Se muestra en la ficha (`GET /api/alojamientos/{id}` → campo `distancias`) |
| 4 | **Precio sugerido por ubicación** | Función `fn_precio_sugerido(tipo, capacidad, lon, lat, excluir_id)`. Explicación más abajo. Endpoint: `GET /api/alojamientos/precio-sugerido` |
| 5 | **Vista materializada "Presión turística por barrio"** | `mv_presion_turistica_barrio`: por cada barrio y mes entrega alojamientos activos (`ST_Contains`), noches reservadas, % de ocupación y alojamientos por km². Endpoints: `GET /api/mapa/presion-turistica?mes=AAAA-MM` (GeoJSON para el mapa) y `POST /api/admin/refrescar-vista` |

### ¿Cómo se diseñó la consulta de precio sugerido?

El objetivo es responder: *"¿cuánto cobran, en promedio, los alojamientos parecidos al mío que están cerca?"*

```sql
SELECT ROUND(AVG(a.precio_base), 0) AS precio_sugerido,
       COUNT(*)                     AS cantidad_similares,
       MIN(a.precio_base)           AS precio_minimo,
       MAX(a.precio_base)           AS precio_maximo
FROM alojamiento a
WHERE a.estado = 'ACTIVO'
  AND a.tipo = :tipo                         -- mismo tipo
  AND a.capacidad = :capacidad               -- misma capacidad
  AND a.id <> :mi_alojamiento                -- no compararse consigo mismo
  AND ST_DWithin(a.ubicacion::geography,     -- a 1 km o menos (en metros)
                 ST_SetSRID(ST_MakePoint(:lon, :lat), 4326)::geography,
                 1000);
```

Decisiones del diseño:
1. **Similares = mismo `tipo` y misma `capacidad`**: una casa para 6 personas no se compara con un estudio para 2.
2. **Se convierte a `geography`** para que el radio sea de 1000 **metros** reales; con `geometry` en SRID 4326 la distancia quedaría en grados.
3. **`ST_DWithin` en vez de `ST_Distance(...) < 1000`**, porque `ST_DWithin` aprovecha el índice GIST `idx_alojamiento_ubicacion_geog` y no calcula la distancia a toda la tabla.
4. Solo se consideran alojamientos **activos**, y además del promedio se devuelven el mínimo, el máximo y la cantidad de alojamientos comparados, para que el anfitrión sepa qué tan confiable es la sugerencia (si `cantidad_similares = 0`, no hay datos para sugerir).
5. Se encapsuló en una **función SQL** para poder reutilizarla desde la API y desde `psql`.

### Otros triggers y reglas implementadas

| Objeto | Qué hace |
|--------|----------|
| `trg_b_asignar_barrio` | Asigna `barrio_id` automáticamente según el polígono que contiene la ubicación (`ST_Contains`) |
| `trg_validar_reserva` | Impide reservas con fechas que se cruzan, sobre fechas bloqueadas, con más huéspedes que la capacidad o con fecha de inicio pasada. **Calcula `monto_total`** noche a noche con `fn_calcular_monto` (precio de temporada o precio base) |
| `trg_validar_resena` | Solo se puede reseñar una reserva pagada cuyo check-out ya pasó |
| `fn_precio_noche` / `fn_calcular_monto` | Tarifas por temporada |
| Pago (`ReservaRepositorio.pagar`) | **Transacción JDBC**: `SELECT … FOR UPDATE`, luego `INSERT pago` y `UPDATE reserva`, con `commit` o `rollback` |

---

## 6. Modelo de datos

```
usuario (id, nombre, email, password_hash, rol, telefono)
   │ 1..*                                     categoria_poi (id, nombre)
   ▼                                               │ 1..*
alojamiento (id, anfitrion_id, titulo, tipo,       ▼
             capacidad, precio_base,          punto_interes (id, nombre, categoria_id, ubicacion POINT)
             ubicacion POINT, barrio_id, estado)    │
   │   │   │   └──────── distancia_poi (alojamiento_id, categoria_id, punto_interes_id, distancia_m)
   │   │   └──────────── tarifa_temporada (fecha_inicio, fecha_fin, precio_noche)
   │   └──────────────── bloqueo (fecha_inicio, fecha_fin, motivo)
   ▼
reserva (id, alojamiento_id, huesped_id, fecha_inicio, fecha_fin, cantidad_huespedes, monto_total, estado)
   ├── pago (reserva_id, monto, metodo, estado)
   └── resena (reserva_id UNIQUE, calificacion 1-5, comentario)

barrio (id, nombre, comuna, geom POLYGON)          zona_restringida (id, nombre, comuna, normativa, geom POLYGON)
mv_presion_turistica_barrio (barrio_id, mes, alojamientos_activos, noches_reservadas, ocupacion_pct, alojamientos_por_km2, geom)
```

Estados de una reserva: `PENDIENTE` → (pago) → `CONFIRMADA` → (check-out) → `COMPLETADA`. Cualquier reserva pendiente o confirmada puede pasar a `CANCELADA`.

---

## 7. Documentación de la API

**URL base:** `http://localhost:8080/api`

- Las respuestas correctas son JSON. Los **errores de cada endpoint** se responden como **texto simple** con su código HTTP (ej. `400 · El alojamiento ya tiene una reserva en esas fechas`). Los errores de autenticación o de permisos (`@PreAuthorize`) y de JSON mal formado vienen como `{"estado": 401, "error": "mensaje"}`.
- Las rutas protegidas necesitan la cabecera `Authorization: Bearer <token>`.
- Las coordenadas se envían como `lat` y `lon` (WGS84). Las respuestas geográficas son **GeoJSON** (`[longitud, latitud]`).

| Código | Significado |
|--------|-------------|
| 200 / 201 | OK / creado |
| 400 | Datos inválidos o **regla violada en un trigger** (zonificación, choque de fechas, etc.) |
| 401 | Sin token, token inválido o token expirado |
| 403 | El rol no tiene permiso, o el recurso no es tuyo |
| 404 | No existe |
| 409 | Conflicto (email repetido, reserva que ya está pagada) |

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

### Ejemplos

#### Login
```http
POST /api/auth/login
Content-Type: application/json

{ "email": "carolina@alojamientos.cl", "password": "clave123" }
```
```json
{
  "token": "eyJ0eXAiOiJKV1QiLCJhbGciOiJIUzI1NiJ9.eyJzdWIiOjIsInJvbCI6IkFORklUUklPTiIs...",
  "usuario": { "id": 2, "nombre": "Carolina Rojas", "email": "carolina@alojamientos.cl", "rol": "ANFITRION", "telefono": "+56922222222" }
}
```

#### Registro
```http
POST /api/auth/registro
{ "nombre": "Luis Pérez", "email": "luis@correo.cl", "password": "secreto1", "rol": "HUESPED", "telefono": "+56900000000" }
```
Responde **201** con el mismo formato que el login.

#### Búsqueda por punto, radio y fechas
```http
GET /api/alojamientos/buscar?lat=-33.0245&lon=-71.5518&radio=1500&inicio=2027-01-15&fin=2027-01-18&huespedes=2&tipo=DEPARTAMENTO
```

| Parámetro | Obligatorio | Descripción |
|-----------|-------------|-------------|
| `lat`, `lon` | Sí | Punto de búsqueda |
| `radio` | No (2000) | Metros, entre 1 y 50000 |
| `inicio`, `fin` | Sí | Check-in y check-out, en formato `AAAA-MM-DD` |
| `huespedes` | No (1) | Capacidad mínima |
| `tipo` | No | `DEPARTAMENTO`, `CABANA` o `CASA` |

```json
{
  "type": "FeatureCollection",
  "total": 5,
  "features": [
    {
      "type": "Feature",
      "geometry": { "type": "Point", "coordinates": [-71.552, -33.0235] },
      "properties": {
        "id": 15, "titulo": "Depto Viña Centro con balcón", "tipo": "DEPARTAMENTO",
        "capacidad": 4, "dormitorios": 2, "banos": 1, "precio_base": 62000,
        "direccion": "Quinta 250, Viña del Mar", "barrio": "Viña Centro", "comuna": "Viña del Mar",
        "lat": -33.0235, "lon": -71.552, "estado": "ACTIVO", "anfitrion_id": 2,
        "distancia_m": 112, "monto_estadia": 186000, "calificacion": 4
      }
    }
  ]
}
```

#### Ficha de un alojamiento (incluye las distancias del procedimiento almacenado)
```http
GET /api/alojamientos/1
```
```json
{
  "id": 1, "titulo": "Depto vista al mar en Acapulco", "tipo": "DEPARTAMENTO", "capacidad": 4,
  "precio_base": 65000, "barrio": "Viña Norte (Las Salinas - Acapulco)", "anfitrion": "Carolina Rojas",
  "calificacion": 4, "lat": -33.015, "lon": -71.5525,
  "geometria": { "type": "Point", "coordinates": [-71.5525, -33.015] },
  "distancias": [
    { "categoria": "PLAYA", "punto_interes": "Playa Acapulco",   "distancia_m": 226.7 },
    { "categoria": "MUSEO", "punto_interes": "Museo Fonck",      "distancia_m": 781.7 },
    { "categoria": "METRO", "punto_interes": "Estación Miramar", "distancia_m": 1121.4 }
  ],
  "tarifas": [ { "id": 1, "nombre": "Temporada alta", "fecha_inicio": "…", "fecha_fin": "…", "precio_noche": 85000 } ],
  "bloqueos": [],
  "fechas_ocupadas": [ { "fecha_inicio": "…", "fecha_fin": "…" } ]
}
```

#### Publicar un alojamiento (ANFITRION)
```http
POST /api/alojamientos
Authorization: Bearer <token>

{
  "titulo": "Depto nuevo en Viña", "descripcion": "Luminoso", "direccion": "Valparaíso 500",
  "tipo": "DEPARTAMENTO", "capacidad": 2, "dormitorios": 1, "banos": 1,
  "precio_base": 40000, "lat": -33.0255, "lon": -71.5505
}
```
Responde **201** con la ficha completa (el barrio y las distancias ya vienen calculados por los triggers).

Si la ubicación está en una zona restringida (por ejemplo `lat: -33.0420, lon: -71.6270`), responde **400** con el mensaje del trigger:
```
No se puede publicar el alojamiento: la ubicación está dentro de la zona restringida "Zona Típica Cerros Alegre y Concepción" (normativa municipal de arriendo turístico de corto plazo)
```

#### Precio sugerido (ANFITRION)
Para un alojamiento que todavía no se publica:
```http
GET /api/alojamientos/precio-sugerido?tipo=DEPARTAMENTO&capacidad=4&lat=-33.024&lon=-71.551
```
Para uno que ya existe: `GET /api/alojamientos/precio-sugerido?alojamiento_id=2`
```json
{ "precio_sugerido": 58750, "cantidad_similares": 4, "precio_minimo": 55000, "precio_maximo": 62000,
  "tipo": "DEPARTAMENTO", "capacidad": 4, "radio_m": 1000 }
```

#### Tarifa de temporada y bloqueo (dueño)
```http
POST /api/alojamientos/2/tarifas
{ "nombre": "Fiestas Patrias", "fecha_inicio": "2027-09-15", "fecha_fin": "2027-09-20", "precio_noche": 80000 }

POST /api/alojamientos/2/bloqueos
{ "fecha_inicio": "2027-03-01", "fecha_fin": "2027-03-05", "motivo": "Pintura" }
```

#### Reservar (HUESPED)
```http
POST /api/reservas
Authorization: Bearer <token>

{ "alojamiento_id": 2, "fecha_inicio": "2027-01-15", "fecha_fin": "2027-01-18", "cantidad_huespedes": 2 }
```
```json
{ "id": 19, "alojamiento_id": 2, "alojamiento": "Depto céntrico Plaza Vergara", "huesped": "Ana Torres",
  "fecha_inicio": "2027-01-15", "fecha_fin": "2027-01-18", "noches": 3, "cantidad_huespedes": 2,
  "monto_total": 174000, "estado": "PENDIENTE", "anfitrion_id": 2, "huesped_id": 4, "resena_id": null }
```
Si las fechas chocan con otra reserva, responde **400** con `"El alojamiento ya tiene una reserva en esas fechas"` (lo lanza el trigger).

#### Pagar (HUESPED)
```http
POST /api/reservas/19/pagar
{ "metodo": "TARJETA_DEBITO" }          // TARJETA_CREDITO | TARJETA_DEBITO | TRANSFERENCIA
```
```json
{ "pago": { "id": 15, "monto": 174000, "metodo": "TARJETA_DEBITO", "estado": "APROBADO", "fecha": "…" },
  "reserva": { "id": 19, "estado": "CONFIRMADA", "...": "..." } }
```

#### Reseñar (HUESPED, después del check-out)
```http
POST /api/reservas/9/resena
{ "calificacion": 5, "comentario": "Excelente" }
```

#### Mapa de presión turística (ANFITRION, ADMIN)
```http
GET /api/mapa/presion-turistica?mes=2027-01
```
```json
{
  "type": "FeatureCollection", "mes": "2027-01",
  "features": [
    { "type": "Feature",
      "geometry": { "type": "Polygon", "coordinates": [[[-71.595, -33.045], [-71.565, -33.045], "..."]] },
      "properties": { "barrio_id": 4, "barrio": "Recreo", "comuna": "Viña del Mar", "mes": "2027-01-01",
                      "dias_mes": 31, "alojamientos_activos": 2, "noches_reservadas": 7,
                      "ocupacion_pct": 11.29, "area_km2": 7.75, "alojamientos_por_km2": 0.26 } }
  ]
}
```

#### Crear una zona restringida (ADMIN)
```http
POST /api/zonas-restringidas
{ "nombre": "Sector residencial", "comuna": "Viña del Mar", "normativa": "Ordenanza 123",
  "geometria": { "type": "Polygon",
                 "coordinates": [[[-71.54,-32.97],[-71.53,-32.97],[-71.53,-32.96],[-71.54,-32.96],[-71.54,-32.97]]] } }
```

---

## 8. Solución de problemas

| Problema | Solución |
|----------|----------|
| `could not open extension control file ".../postgis.control"` | PostGIS no está instalado para tu versión de PostgreSQL (ver los requisitos de la Opción B) |
| `password authentication failed for user "postgres"` al iniciar el backend | Define `DB_PASSWORD` con tu contraseña real (Paso 2) |
| `Address already in use` / el puerto 8080 está ocupado | Usa otro puerto: `PORT=8081` y cambia `frontend/js/config.js` |
| El frontend muestra "No se pudo conectar con la API" | Revisa que el backend esté corriendo y que la URL en `frontend/js/config.js` sea la correcta |
| Con Docker, los cambios en `script.sql` no se aplican | El script solo se ejecuta con el volumen vacío: `docker compose down -v` y vuelve a levantar |
| Con Docker en Mac M1/M2/M3, la base de datos tarda en partir | Es normal: la imagen de PostGIS corre emulada (`platform: linux/amd64`) |
| El mapa se ve gris | Las teselas se descargan desde OpenStreetMap, así que se necesita conexión a internet |
