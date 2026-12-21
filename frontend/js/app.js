// =====================================================================
//  Lógica de la interfaz (JavaScript sin frameworks)
// =====================================================================

const CENTRO_INICIAL = [-33.0245, -71.5518];   // Viña del Mar

let mapaBuscar = null;
let mapaPublicar = null;
let mapaPresion = null;

// Capas (grupos de dibujos) del mapa de búsqueda
let capaResultados = null;
let capaPoi = null;
let capaBarrios = null;
let capaZonas = null;
let marcadorBusqueda = null;
let circuloBusqueda = null;

let marcadorPublicar = null;
let capaPresion = null;

// ---------------------------------------------------------------------
//  Utilidades
// ---------------------------------------------------------------------

function el(id) {
    return document.getElementById(id);
}

function mostrarMensaje(texto, esError) {
    const caja = el("mensaje");
    caja.textContent = texto;
    caja.className = esError ? "error" : "exito";
    setTimeout(function () {
        caja.className = "oculto";
    }, 5000);
}

function formatoPesos(valor) {
    if (valor === null || valor === undefined) {
        return "-";
    }
    return "$" + Number(valor).toLocaleString("es-CL");
}

function formatoDistancia(metros) {
    if (metros >= 1000) {
        return (metros / 1000).toFixed(1) + " km";
    }
    return Math.round(metros) + " m";
}

// Fecha "AAAA-MM-DD" sumando días a hoy
function fechaDentroDe(dias) {
    const fecha = new Date();
    fecha.setDate(fecha.getDate() + dias);
    return fecha.toISOString().substring(0, 10);
}

// Evita que texto escrito por usuarios se interprete como HTML
function escapar(texto) {
    if (texto === null || texto === undefined) {
        return "";
    }
    return String(texto)
        .replace(/&/g, "&amp;")
        .replace(/</g, "&lt;")
        .replace(/>/g, "&gt;")
        .replace(/"/g, "&quot;");
}

function nombreTipo(tipo) {
    if (tipo === "CABANA") return "Cabaña";
    if (tipo === "CASA") return "Casa";
    return "Departamento";
}

// ---------------------------------------------------------------------
//  Menú y vistas
// ---------------------------------------------------------------------

function mostrarVista(idVista) {
    const vistas = document.querySelectorAll(".vista");
    for (let i = 0; i < vistas.length; i++) {
        vistas[i].classList.add("oculto");
    }
    el(idVista).classList.remove("oculto");

    const pestanas = document.querySelectorAll(".pestana");
    for (let i = 0; i < pestanas.length; i++) {
        if (pestanas[i].dataset.vista === idVista) {
            pestanas[i].classList.add("activa");
        } else {
            pestanas[i].classList.remove("activa");
        }
    }

    // Leaflet necesita recalcular el tamaño cuando el mapa estaba oculto
    if (idVista === "vista-buscar") {
        mapaBuscar.invalidateSize();
    } else if (idVista === "vista-reservas") {
        cargarReservas();
    } else if (idVista === "vista-anfitrion") {
        iniciarMapaPublicar();
        cargarMisAlojamientos();
    } else if (idVista === "vista-presion") {
        iniciarMapaPresion();
        cargarMesesPresion();
    }
}

// Muestra u oculta botones según el rol del usuario (la API igual valida los permisos)
function actualizarMenu() {
    const usuario = obtenerUsuario();
    const rol = usuario === null ? "" : usuario.rol;

    mostrarElementos(".sin-sesion", usuario === null);
    mostrarElementos(".solo-sesion", usuario !== null);
    mostrarElementos(".solo-anfitrion", rol === "ANFITRION" || rol === "ADMIN");
    mostrarElementos(".solo-admin", rol === "ADMIN");

    if (usuario !== null) {
        el("nombre-usuario").textContent = usuario.nombre + " (" + usuario.rol + ")";
    }
}

function mostrarElementos(selector, visible) {
    const elementos = document.querySelectorAll(selector);
    for (let i = 0; i < elementos.length; i++) {
        if (visible) {
            elementos[i].classList.remove("no-permitido");
        } else {
            elementos[i].classList.add("no-permitido");
        }
    }
}

// ---------------------------------------------------------------------
//  Mapa de búsqueda
// ---------------------------------------------------------------------

function crearMapa(idDiv) {
    const mapa = L.map(idDiv).setView(CENTRO_INICIAL, 13);
    L.tileLayer("https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png", {
        maxZoom: 19,
        attribution: "&copy; OpenStreetMap"
    }).addTo(mapa);
    return mapa;
}

function iniciarMapaBuscar() {
    mapaBuscar = crearMapa("mapa-buscar");
    capaResultados = L.layerGroup().addTo(mapaBuscar);

    mapaBuscar.on("click", function (evento) {
        el("b-lat").value = evento.latlng.lat.toFixed(5);
        el("b-lon").value = evento.latlng.lng.toFixed(5);
        dibujarPuntoBusqueda();
    });

    el("b-inicio").value = fechaDentroDe(7);
    el("b-fin").value = fechaDentroDe(10);
    dibujarPuntoBusqueda();
    cargarCapasGeograficas();
}

function dibujarPuntoBusqueda() {
    const lat = Number(el("b-lat").value);
    const lon = Number(el("b-lon").value);
    const radio = Number(el("b-radio").value);

    if (marcadorBusqueda !== null) {
        mapaBuscar.removeLayer(marcadorBusqueda);
        mapaBuscar.removeLayer(circuloBusqueda);
    }
    marcadorBusqueda = L.circleMarker([lat, lon], { radius: 7, color: "#1d4ed8", fillOpacity: 1 }).addTo(mapaBuscar);
    circuloBusqueda = L.circle([lat, lon], { radius: radio, color: "#1d4ed8", fillOpacity: 0.05 }).addTo(mapaBuscar);
}

async function cargarCapasGeograficas() {
    try {
        const pois = await llamarApi("GET", "/puntos-interes");
        capaPoi = L.geoJSON(pois, {
            pointToLayer: function (feature, latlng) {
                return L.circleMarker(latlng, { radius: 5, color: colorCategoria(feature.properties.categoria), fillOpacity: 0.9 });
            },
            onEachFeature: function (feature, capa) {
                capa.bindTooltip(feature.properties.categoria + ": " + feature.properties.nombre);
            }
        });

        const barrios = await llamarApi("GET", "/barrios");
        capaBarrios = L.geoJSON(barrios, {
            style: { color: "#6b7280", weight: 1, fillOpacity: 0.05, dashArray: "4" },
            onEachFeature: function (feature, capa) {
                capa.bindTooltip(feature.properties.nombre + " (" + feature.properties.comuna + ")");
            }
        });

        const zonas = await llamarApi("GET", "/zonas-restringidas");
        capaZonas = L.geoJSON(zonas, {
            style: { color: "#dc2626", weight: 2, fillOpacity: 0.25 },
            onEachFeature: function (feature, capa) {
                capa.bindTooltip("Zona restringida: " + feature.properties.nombre);
            }
        });

        actualizarCapas();
    } catch (e) {
        mostrarMensaje(e.message, true);
    }
}

function colorCategoria(categoria) {
    if (categoria === "METRO") return "#7c3aed";
    if (categoria === "PLAYA") return "#0891b2";
    if (categoria === "MUSEO") return "#ca8a04";
    return "#374151";
}

function actualizarCapas() {
    mostrarCapa(capaPoi, el("capa-poi").checked);
    mostrarCapa(capaBarrios, el("capa-barrios").checked);
    mostrarCapa(capaZonas, el("capa-zonas").checked);
}

function mostrarCapa(capa, visible) {
    if (capa === null) {
        return;
    }
    if (visible) {
        capa.addTo(mapaBuscar);
    } else {
        mapaBuscar.removeLayer(capa);
    }
}

// ---------------------------------------------------------------------
//  Búsqueda (endpoint con ST_DWithin)
// ---------------------------------------------------------------------

async function buscar(evento) {
    evento.preventDefault();
    dibujarPuntoBusqueda();

    const ruta = "/alojamientos/buscar"
        + "?lat=" + el("b-lat").value
        + "&lon=" + el("b-lon").value
        + "&radio=" + el("b-radio").value
        + "&inicio=" + el("b-inicio").value
        + "&fin=" + el("b-fin").value
        + "&huespedes=" + el("b-huespedes").value
        + "&tipo=" + el("b-tipo").value;

    try {
        const geojson = await llamarApi("GET", ruta);
        mostrarResultados(geojson);
    } catch (e) {
        mostrarMensaje(e.message, true);
    }
}

function mostrarResultados(geojson) {
    capaResultados.clearLayers();
    el("titulo-resultados").textContent = geojson.total + " alojamientos disponibles";

    let html = "";
    for (let i = 0; i < geojson.features.length; i++) {
        const p = geojson.features[i].properties;
        html += "<div class='resultado' onclick='verDetalle(" + p.id + ")'>"
            + "<b>" + escapar(p.titulo) + "</b><br>"
            + nombreTipo(p.tipo) + " · " + p.capacidad + " personas · " + escapar(p.barrio || "") + "<br>"
            + "📍 a " + formatoDistancia(p.distancia_m)
            + " · Total estadía: <b>" + formatoPesos(p.monto_estadia) + "</b>"
            + (p.calificacion !== null ? " · ⭐ " + p.calificacion : "")
            + "</div>";
    }
    el("resultados").innerHTML = html;

    // Marcadores en el mapa (GeoJSON devuelto por la API)
    const capa = L.geoJSON(geojson, {
        onEachFeature: function (feature, marcador) {
            marcador.bindTooltip(feature.properties.titulo + " - " + formatoPesos(feature.properties.monto_estadia));
            marcador.on("click", function () {
                verDetalle(feature.properties.id);
            });
        }
    });
    capaResultados.addLayer(capa);

    if (geojson.features.length > 0) {
        mapaBuscar.fitBounds(circuloBusqueda.getBounds());
    }
}

// ---------------------------------------------------------------------
//  Ficha del alojamiento
// ---------------------------------------------------------------------

async function verDetalle(id) {
    try {
        const a = await llamarApi("GET", "/alojamientos/" + id);
        const resenas = await llamarApi("GET", "/alojamientos/" + id + "/resenas");

        let html = "<button class='cerrar' onclick='cerrarDetalle()'>✕</button>"
            + "<h2>" + escapar(a.titulo) + "</h2>"
            + "<p>" + escapar(a.descripcion || "") + "</p>"
            + "<p>" + nombreTipo(a.tipo) + " · " + a.capacidad + " personas · " + a.dormitorios + " dormitorios · "
            + a.banos + " baños<br>" + escapar(a.direccion || "") + " · " + escapar(a.barrio || "Sin barrio") + "<br>"
            + "Anfitrión: " + escapar(a.anfitrion) + " · Precio base: <b>" + formatoPesos(a.precio_base) + "</b> / noche"
            + (a.calificacion !== null ? " · ⭐ " + a.calificacion : "") + "</p>";

        // Distancias calculadas por el procedimiento almacenado
        html += "<h3>Cercanía</h3><ul>";
        for (let i = 0; i < a.distancias.length; i++) {
            const d = a.distancias[i];
            html += "<li>" + d.categoria + ": " + escapar(d.punto_interes) + " a <b>" + formatoDistancia(d.distancia_m) + "</b></li>";
        }
        html += "</ul>";

        if (a.tarifas.length > 0) {
            html += "<h3>Tarifas de temporada</h3><ul>";
            for (let i = 0; i < a.tarifas.length; i++) {
                const t = a.tarifas[i];
                html += "<li>" + escapar(t.nombre) + ": " + t.fecha_inicio + " al " + t.fecha_fin + " → " + formatoPesos(t.precio_noche) + "</li>";
            }
            html += "</ul>";
        }

        if (a.fechas_ocupadas.length > 0) {
            html += "<h3>Fechas ocupadas</h3><p>";
            for (let i = 0; i < a.fechas_ocupadas.length; i++) {
                html += a.fechas_ocupadas[i].fecha_inicio + " → " + a.fechas_ocupadas[i].fecha_fin + "<br>";
            }
            html += "</p>";
        }

        const usuario = obtenerUsuario();
        if (usuario !== null && usuario.rol === "HUESPED") {
            html += "<button onclick='reservar(" + a.id + ")'>Reservar del " + el("b-inicio").value
                + " al " + el("b-fin").value + " (" + el("b-huespedes").value + " personas)</button>";
        } else if (usuario === null) {
            html += "<p class='ayuda'>Inicia sesión como huésped para reservar.</p>";
        }

        html += "<h3>Reseñas (" + resenas.length + ")</h3>";
        for (let i = 0; i < resenas.length; i++) {
            const r = resenas[i];
            html += "<p>⭐ " + r.calificacion + " — " + escapar(r.comentario || "") + " <i>(" + escapar(r.huesped) + ")</i></p>";
        }

        el("detalle").innerHTML = html;
        el("detalle").classList.remove("oculto");
        mapaBuscar.setView([a.lat, a.lon], 15);
    } catch (e) {
        mostrarMensaje(e.message, true);
    }
}

function cerrarDetalle() {
    el("detalle").classList.add("oculto");
}

async function reservar(alojamientoId) {
    const cuerpo = {
        alojamiento_id: alojamientoId,
        fecha_inicio: el("b-inicio").value,
        fecha_fin: el("b-fin").value,
        cantidad_huespedes: Number(el("b-huespedes").value)
    };
    try {
        const reserva = await llamarApi("POST", "/reservas", cuerpo);
        mostrarMensaje("Reserva #" + reserva.id + " creada por " + formatoPesos(reserva.monto_total) + ". Págala en la pestaña Reservas.", false);
        cerrarDetalle();
    } catch (e) {
        mostrarMensaje(e.message, true);
    }
}

// ---------------------------------------------------------------------
//  Reservas
// ---------------------------------------------------------------------

async function cargarReservas() {
    const usuario = obtenerUsuario();
    if (usuario === null) {
        return;
    }
    if (usuario.rol === "HUESPED") {
        el("titulo-reservas").textContent = "Mis reservas";
    } else if (usuario.rol === "ANFITRION") {
        el("titulo-reservas").textContent = "Reservas de mis alojamientos";
    } else {
        el("titulo-reservas").textContent = "Todas las reservas";
    }

    try {
        const reservas = await llamarApi("GET", "/reservas");
        let html = "<table><tr><th>#</th><th>Alojamiento</th><th>Huésped</th><th>Llegada</th><th>Salida</th>"
            + "<th>Noches</th><th>Personas</th><th>Total</th><th>Estado</th><th>Acciones</th></tr>";

        for (let i = 0; i < reservas.length; i++) {
            const r = reservas[i];
            html += "<tr><td>" + r.id + "</td><td>" + escapar(r.alojamiento) + "</td><td>" + escapar(r.huesped) + "</td>"
                + "<td>" + r.fecha_inicio + "</td><td>" + r.fecha_fin + "</td><td>" + r.noches + "</td>"
                + "<td>" + r.cantidad_huespedes + "</td><td>" + formatoPesos(r.monto_total) + "</td>"
                + "<td><span class='estado " + r.estado + "'>" + r.estado + "</span></td><td>"
                + accionesReserva(r, usuario) + "</td></tr>";
        }
        html += "</table>";
        if (reservas.length === 0) {
            html = "<p>No hay reservas.</p>";
        }
        el("tabla-reservas").innerHTML = html;
    } catch (e) {
        mostrarMensaje(e.message, true);
    }
}

function accionesReserva(r, usuario) {
    let html = "";
    if (usuario.rol === "HUESPED" && r.estado === "PENDIENTE") {
        html += "<select id='metodo-" + r.id + "'>"
            + "<option value='TARJETA_CREDITO'>Crédito</option>"
            + "<option value='TARJETA_DEBITO'>Débito</option>"
            + "<option value='TRANSFERENCIA'>Transferencia</option></select> "
            + "<button onclick='pagar(" + r.id + ")'>Pagar</button> ";
    }
    if (r.estado === "PENDIENTE" || r.estado === "CONFIRMADA") {
        html += "<button class='secundario' onclick='cancelar(" + r.id + ")'>Cancelar</button> ";
    }
    const hoy = new Date().toISOString().substring(0, 10);
    if (usuario.rol === "HUESPED" && (r.estado === "COMPLETADA" || r.estado === "CONFIRMADA")
        && r.fecha_fin <= hoy && r.resena_id === null) {
        html += "<button class='secundario' onclick='resenar(" + r.id + ")'>Reseñar</button>";
    }
    return html;
}

async function pagar(id) {
    try {
        await llamarApi("POST", "/reservas/" + id + "/pagar", { metodo: el("metodo-" + id).value });
        mostrarMensaje("Pago registrado. Reserva confirmada.", false);
        cargarReservas();
    } catch (e) {
        mostrarMensaje(e.message, true);
    }
}

async function cancelar(id) {
    if (!confirm("¿Cancelar la reserva #" + id + "?")) {
        return;
    }
    try {
        await llamarApi("PUT", "/reservas/" + id + "/cancelar");
        mostrarMensaje("Reserva cancelada", false);
        cargarReservas();
    } catch (e) {
        mostrarMensaje(e.message, true);
    }
}

async function resenar(id) {
    const calificacion = prompt("Calificación de 1 a 5:");
    if (calificacion === null) {
        return;
    }
    const comentario = prompt("Comentario (opcional):") || "";
    try {
        await llamarApi("POST", "/reservas/" + id + "/resena", { calificacion: Number(calificacion), comentario: comentario });
        mostrarMensaje("¡Gracias por tu reseña!", false);
        cargarReservas();
    } catch (e) {
        mostrarMensaje(e.message, true);
    }
}

// ---------------------------------------------------------------------
//  Anfitrión: publicar, precio sugerido, tarifas
// ---------------------------------------------------------------------

function iniciarMapaPublicar() {
    if (mapaPublicar !== null) {
        mapaPublicar.invalidateSize();
        return;
    }
    mapaPublicar = crearMapa("mapa-publicar");
    mapaPublicar.on("click", function (evento) {
        el("p-lat").value = evento.latlng.lat.toFixed(6);
        el("p-lon").value = evento.latlng.lng.toFixed(6);
        if (marcadorPublicar !== null) {
            mapaPublicar.removeLayer(marcadorPublicar);
        }
        marcadorPublicar = L.marker(evento.latlng).addTo(mapaPublicar);
    });

    // Se muestran las zonas restringidas para que el anfitrión las vea
    llamarApi("GET", "/zonas-restringidas").then(function (zonas) {
        L.geoJSON(zonas, {
            style: { color: "#dc2626", weight: 2, fillOpacity: 0.25 },
            onEachFeature: function (feature, capa) {
                capa.bindTooltip("Zona restringida: " + feature.properties.nombre);
            }
        }).addTo(mapaPublicar);
    });
}

async function cargarMisAlojamientos() {
    try {
        const lista = await llamarApi("GET", "/alojamientos/mios");
        let html = "<table><tr><th>#</th><th>Título</th><th>Tipo</th><th>Cap.</th><th>Precio</th><th>Barrio</th><th>Estado</th><th></th></tr>";
        let opciones = "";

        for (let i = 0; i < lista.length; i++) {
            const a = lista[i];
            html += "<tr><td>" + a.id + "</td><td>" + escapar(a.titulo) + "</td><td>" + nombreTipo(a.tipo) + "</td>"
                + "<td>" + a.capacidad + "</td><td>" + formatoPesos(a.precio_base) + "</td><td>" + escapar(a.barrio || "-") + "</td>"
                + "<td>" + a.estado + "</td><td>"
                + "<button class='secundario' onclick='sugerirPrecioExistente(" + a.id + ")'>Precio sugerido</button> "
                + (a.estado === "ACTIVO" ? "<button class='secundario' onclick='desactivar(" + a.id + ")'>Desactivar</button>" : "")
                + "</td></tr>";
            opciones += "<option value='" + a.id + "'>" + a.id + " - " + escapar(a.titulo) + "</option>";
        }
        html += "</table>";
        el("mis-alojamientos").innerHTML = lista.length === 0 ? "<p>Aún no publicas alojamientos.</p>" : html;
        el("t-alojamiento").innerHTML = opciones;
    } catch (e) {
        mostrarMensaje(e.message, true);
    }
}

async function publicar(evento) {
    evento.preventDefault();
    const cuerpo = {
        titulo: el("p-titulo").value,
        descripcion: el("p-descripcion").value,
        direccion: el("p-direccion").value,
        tipo: el("p-tipo").value,
        capacidad: Number(el("p-capacidad").value),
        dormitorios: Number(el("p-dormitorios").value),
        banos: Number(el("p-banos").value),
        precio_base: Number(el("p-precio").value),
        lat: Number(el("p-lat").value),
        lon: Number(el("p-lon").value)
    };
    try {
        const nuevo = await llamarApi("POST", "/alojamientos", cuerpo);
        mostrarMensaje("Alojamiento #" + nuevo.id + " publicado en " + (nuevo.barrio || "zona sin barrio"), false);
        el("form-publicar").reset();
        cargarMisAlojamientos();
    } catch (e) {
        // Aquí aparece, por ejemplo, el mensaje del trigger de zonificación municipal
        mostrarMensaje(e.message, true);
    }
}

async function sugerirPrecioNuevo() {
    if (el("p-lat").value === "" || el("p-lon").value === "") {
        mostrarMensaje("Primero ubica el alojamiento en el mapa", true);
        return;
    }
    const ruta = "/alojamientos/precio-sugerido?tipo=" + el("p-tipo").value
        + "&capacidad=" + el("p-capacidad").value
        + "&lat=" + el("p-lat").value + "&lon=" + el("p-lon").value;
    try {
        const s = await llamarApi("GET", ruta);
        el("precio-sugerido").innerHTML = textoPrecioSugerido(s);
        if (s.precio_sugerido !== null) {
            el("p-precio").value = s.precio_sugerido;
        }
    } catch (e) {
        mostrarMensaje(e.message, true);
    }
}

async function sugerirPrecioExistente(id) {
    try {
        const s = await llamarApi("GET", "/alojamientos/precio-sugerido?alojamiento_id=" + id);
        mostrarMensaje("Alojamiento #" + id + ": " + textoPrecioSugerido(s).replace(/<[^>]*>/g, ""), false);
    } catch (e) {
        mostrarMensaje(e.message, true);
    }
}

function textoPrecioSugerido(s) {
    if (s.cantidad_similares === 0) {
        return "No hay alojamientos similares a 1 km para comparar.";
    }
    return "Precio sugerido: <b>" + formatoPesos(s.precio_sugerido) + "</b> (promedio de " + s.cantidad_similares
        + " similares a 1 km; rango " + formatoPesos(s.precio_minimo) + " - " + formatoPesos(s.precio_maximo) + ")";
}

async function desactivar(id) {
    if (!confirm("¿Desactivar el alojamiento #" + id + "?")) {
        return;
    }
    try {
        await llamarApi("DELETE", "/alojamientos/" + id);
        mostrarMensaje("Alojamiento desactivado", false);
        cargarMisAlojamientos();
    } catch (e) {
        mostrarMensaje(e.message, true);
    }
}

async function guardarTarifa(evento) {
    evento.preventDefault();
    const id = el("t-alojamiento").value;
    const cuerpo = {
        nombre: el("t-nombre").value,
        fecha_inicio: el("t-inicio").value,
        fecha_fin: el("t-fin").value,
        precio_noche: Number(el("t-precio").value)
    };
    try {
        await llamarApi("POST", "/alojamientos/" + id + "/tarifas", cuerpo);
        mostrarMensaje("Tarifa guardada", false);
    } catch (e) {
        mostrarMensaje(e.message, true);
    }
}

// ---------------------------------------------------------------------
//  Presión turística (vista materializada)
// ---------------------------------------------------------------------

function iniciarMapaPresion() {
    if (mapaPresion !== null) {
        mapaPresion.invalidateSize();
        return;
    }
    mapaPresion = crearMapa("mapa-presion");
    mapaPresion.setView([-33.01, -71.58], 12);
}

async function cargarMesesPresion() {
    try {
        const meses = await llamarApi("GET", "/mapa/meses");
        let opciones = "";
        for (let i = 0; i < meses.length; i++) {
            opciones += "<option value='" + meses[i].mes + "'>" + meses[i].mes + "</option>";
        }
        const seleccionado = el("pr-mes").value;
        el("pr-mes").innerHTML = opciones;
        if (seleccionado !== "") {
            el("pr-mes").value = seleccionado;
        }
        if (meses.length > 0) {
            cargarPresion();
        }
    } catch (e) {
        mostrarMensaje(e.message, true);
    }
}

function colorOcupacion(pct) {
    if (pct > 20) return "#800026";
    if (pct > 10) return "#e31a1c";
    if (pct > 5) return "#fd8d3c";
    if (pct > 2) return "#fed976";
    return "#ffffcc";
}

async function cargarPresion() {
    try {
        const geojson = await llamarApi("GET", "/mapa/presion-turistica?mes=" + el("pr-mes").value);

        if (capaPresion !== null) {
            mapaPresion.removeLayer(capaPresion);
        }
        capaPresion = L.geoJSON(geojson, {
            style: function (feature) {
                return { color: "#555", weight: 1, fillColor: colorOcupacion(feature.properties.ocupacion_pct), fillOpacity: 0.7 };
            },
            onEachFeature: function (feature, capa) {
                const p = feature.properties;
                capa.bindTooltip("<b>" + p.barrio + "</b><br>Alojamientos activos: " + p.alojamientos_activos
                    + "<br>Noches reservadas: " + p.noches_reservadas + "<br>Ocupación: " + p.ocupacion_pct + "%");
            }
        }).addTo(mapaPresion);

        let html = "<table><tr><th>Barrio</th><th>Comuna</th><th>Activos</th><th>Noches</th><th>Ocupación</th><th>Aloj/km²</th></tr>";
        for (let i = 0; i < geojson.features.length; i++) {
            const p = geojson.features[i].properties;
            html += "<tr><td>" + escapar(p.barrio) + "</td><td>" + escapar(p.comuna) + "</td><td>" + p.alojamientos_activos + "</td>"
                + "<td>" + p.noches_reservadas + "</td><td>" + p.ocupacion_pct + "%</td><td>" + (p.alojamientos_por_km2 || 0) + "</td></tr>";
        }
        html += "</table>";
        el("tabla-presion").innerHTML = html;
    } catch (e) {
        mostrarMensaje(e.message, true);
    }
}

async function accionAdmin(ruta) {
    try {
        const r = await llamarApi("POST", "/admin/" + ruta);
        mostrarMensaje(r.mensaje + (r.cantidad !== undefined ? " (" + r.cantidad + ")" : ""), false);
        cargarMesesPresion();
    } catch (e) {
        mostrarMensaje(e.message, true);
    }
}

// ---------------------------------------------------------------------
//  Login y registro
// ---------------------------------------------------------------------

async function iniciarSesion(evento) {
    evento.preventDefault();
    try {
        const respuesta = await llamarApi("POST", "/auth/login", {
            email: el("l-email").value,
            password: el("l-password").value
        });
        guardarSesion(respuesta);
        actualizarMenu();
        mostrarMensaje("Bienvenido/a " + respuesta.usuario.nombre, false);
        mostrarVista("vista-buscar");
    } catch (e) {
        mostrarMensaje(e.message, true);
    }
}

async function registrarse(evento) {
    evento.preventDefault();
    try {
        const respuesta = await llamarApi("POST", "/auth/registro", {
            nombre: el("r-nombre").value,
            email: el("r-email").value,
            password: el("r-password").value,
            telefono: el("r-telefono").value,
            rol: el("r-rol").value
        });
        guardarSesion(respuesta);
        actualizarMenu();
        mostrarMensaje("Cuenta creada. ¡Bienvenido/a!", false);
        mostrarVista("vista-buscar");
    } catch (e) {
        mostrarMensaje(e.message, true);
    }
}

// ---------------------------------------------------------------------
//  Inicio: se conectan los botones con sus funciones
// ---------------------------------------------------------------------

function iniciar() {
    iniciarMapaBuscar();
    actualizarMenu();

    const pestanas = document.querySelectorAll(".pestana");
    for (let i = 0; i < pestanas.length; i++) {
        pestanas[i].addEventListener("click", function () {
            mostrarVista(pestanas[i].dataset.vista);
        });
    }

    el("btn-salir").addEventListener("click", function () {
        cerrarSesion();
        actualizarMenu();
        cerrarDetalle();
        mostrarVista("vista-buscar");
    });

    el("form-buscar").addEventListener("submit", buscar);
    el("b-radio").addEventListener("change", dibujarPuntoBusqueda);
    el("capa-poi").addEventListener("change", actualizarCapas);
    el("capa-barrios").addEventListener("change", actualizarCapas);
    el("capa-zonas").addEventListener("change", actualizarCapas);

    el("form-login").addEventListener("submit", iniciarSesion);
    el("form-registro").addEventListener("submit", registrarse);

    el("form-publicar").addEventListener("submit", publicar);
    el("btn-sugerir").addEventListener("click", sugerirPrecioNuevo);
    el("form-tarifa").addEventListener("submit", guardarTarifa);

    el("pr-mes").addEventListener("change", cargarPresion);
    el("btn-refrescar").addEventListener("click", function () { accionAdmin("refrescar-vista"); });
    el("btn-distancias").addEventListener("click", function () { accionAdmin("recalcular-distancias"); });
    el("btn-completar").addEventListener("click", function () { accionAdmin("completar-reservas"); });
}

iniciar();
