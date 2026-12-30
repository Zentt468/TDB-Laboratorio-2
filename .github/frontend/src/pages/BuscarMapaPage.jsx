// src/pages/BuscarMapaPage.jsx
// Búsqueda por punto en el mapa + radio + fechas (Laboratorio 2, Grupo 4).
// Leaflet se carga desde un CDN en index.html, por eso se usa window.L
import React, { useState, useEffect, useRef } from 'react';
import { geoService } from '../services/geoService';

const CENTRO_INICIAL = [-33.0245, -71.5518]; // Viña del Mar

// Color de cada categoría de punto de interés
const colorCategoria = (categoria) => {
  if (categoria === 'METRO') return '#7c3aed';
  if (categoria === 'PLAYA') return '#0891b2';
  if (categoria === 'MUSEO') return '#ca8a04';
  return '#374151';
};

// Fecha "AAAA-MM-DD" sumando días a hoy
const fechaDentroDe = (dias) => {
  const fecha = new Date();
  fecha.setDate(fecha.getDate() + dias);
  return fecha.toISOString().substring(0, 10);
};

const formatoPesos = (valor) => `$${Number(valor || 0).toLocaleString('es-CL')}`;
const formatoDistancia = (metros) =>
  metros >= 1000 ? `${(metros / 1000).toFixed(1)} km` : `${Math.round(metros)} m`;

export default function BuscarMapaPage({ onReservar }) {
  const [filtros, setFiltros] = useState({
    lat: CENTRO_INICIAL[0],
    lon: CENTRO_INICIAL[1],
    radio: 2000,
    fechaInicio: fechaDentroDe(7),
    fechaFin: fechaDentroDe(10),
    huespedes: 2,
    tipo: '',
  });
  const [capas, setCapas] = useState({ puntos: true, barrios: false, zonas: true });
  const [resultados, setResultados] = useState(null);
  const [detalle, setDetalle] = useState(null);
  const [error, setError] = useState('');

  // Referencias a objetos de Leaflet (no se guardan en el estado porque no se dibujan con React)
  const divMapa = useRef(null);
  const mapa = useRef(null);
  const capaResultados = useRef(null);
  const capaBusqueda = useRef(null);
  const capasGeo = useRef({ puntos: null, barrios: null, zonas: null });

  // 1. Crear el mapa una sola vez
  useEffect(() => {
    const L = window.L;
    const nuevoMapa = L.map(divMapa.current).setView(CENTRO_INICIAL, 13);
    L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', {
      maxZoom: 19,
      attribution: '&copy; OpenStreetMap',
    }).addTo(nuevoMapa);

    capaResultados.current = L.layerGroup().addTo(nuevoMapa);
    capaBusqueda.current = L.layerGroup().addTo(nuevoMapa);

    // Al hacer clic en el mapa se elige el punto de búsqueda
    nuevoMapa.on('click', (e) => {
      setFiltros((prev) => ({
        ...prev,
        lat: Number(e.latlng.lat.toFixed(5)),
        lon: Number(e.latlng.lng.toFixed(5)),
      }));
    });

    mapa.current = nuevoMapa;

    // Capas GeoJSON de apoyo
    const cargarCapas = async () => {
      try {
        const puntos = await geoService.getPuntosInteres();
        capasGeo.current.puntos = L.geoJSON(puntos, {
          pointToLayer: (feature, latlng) =>
            L.circleMarker(latlng, { radius: 5, color: colorCategoria(feature.properties.categoria), fillOpacity: 0.9 }),
          onEachFeature: (feature, capa) =>
            capa.bindTooltip(`${feature.properties.categoria}: ${feature.properties.nombre}`),
        });

        const barrios = await geoService.getBarrios();
        capasGeo.current.barrios = L.geoJSON(barrios, {
          style: { color: '#6b7280', weight: 1, fillOpacity: 0.05, dashArray: '4' },
          onEachFeature: (feature, capa) =>
            capa.bindTooltip(`${feature.properties.nombre} (${feature.properties.comuna})`),
        });

        const zonas = await geoService.getZonasRestringidas();
        capasGeo.current.zonas = L.geoJSON(zonas, {
          style: { color: '#dc2626', weight: 2, fillOpacity: 0.25 },
          onEachFeature: (feature, capa) =>
            capa.bindTooltip(`Zona restringida: ${feature.properties.nombre}`),
        });

        setCapas((prev) => ({ ...prev })); // fuerza a dibujar las capas cargadas
      } catch (err) {
        console.error('Error al cargar las capas del mapa:', err);
      }
    };
    cargarCapas();

    return () => {
      nuevoMapa.remove();
      mapa.current = null;
    };
  }, []);

  // 2. Mostrar u ocultar las capas según las casillas
  useEffect(() => {
    if (!mapa.current) return;
    const nombres = ['puntos', 'barrios', 'zonas'];
    for (let i = 0; i < nombres.length; i++) {
      const capa = capasGeo.current[nombres[i]];
      if (!capa) continue;
      if (capas[nombres[i]]) {
        capa.addTo(mapa.current);
      } else {
        mapa.current.removeLayer(capa);
      }
    }
  }, [capas]);

  // 3. Dibujar el punto y el círculo de búsqueda
  useEffect(() => {
    if (!mapa.current) return;
    const L = window.L;
    capaBusqueda.current.clearLayers();
    const centro = [Number(filtros.lat), Number(filtros.lon)];
    L.circleMarker(centro, { radius: 7, color: '#1668e3', fillOpacity: 1 }).addTo(capaBusqueda.current);
    L.circle(centro, { radius: Number(filtros.radio), color: '#1668e3', fillOpacity: 0.05 }).addTo(capaBusqueda.current);
  }, [filtros.lat, filtros.lon, filtros.radio]);

  const handleChange = (e) => {
    const { name, value } = e.target;
    setFiltros((prev) => ({ ...prev, [name]: value }));
  };

  // Llama al endpoint con ST_DWithin y dibuja los resultados
  const handleBuscar = async (e) => {
    e.preventDefault();
    setError('');
    setDetalle(null);
    try {
      const geojson = await geoService.buscarCercanos({
        lat: filtros.lat,
        lon: filtros.lon,
        radio: filtros.radio,
        fechaInicio: filtros.fechaInicio,
        fechaFin: filtros.fechaFin,
        huespedes: filtros.huespedes,
        tipo: filtros.tipo,
      });
      setResultados(geojson);

      const L = window.L;
      capaResultados.current.clearLayers();
      const marcadores = L.geoJSON(geojson, {
        onEachFeature: (feature, marcador) => {
          marcador.bindTooltip(`${feature.properties.titulo} - ${formatoPesos(feature.properties.precio_noche)}/noche`);
          marcador.on('click', () => verDetalle(feature.properties));
        },
      });
      capaResultados.current.addLayer(marcadores);
    } catch (err) {
      const mensaje = err.response?.data?.error || err.response?.data || 'No se pudo realizar la búsqueda.';
      setError(typeof mensaje === 'string' ? mensaje : JSON.stringify(mensaje));
    }
  };

  // Ficha con las distancias calculadas por el procedimiento almacenado
  const verDetalle = async (alojamiento) => {
    try {
      const distancias = await geoService.getDistancias(alojamiento.id_alojamiento);
      setDetalle({ alojamiento, distancias });
      mapa.current.setView([alojamiento.lat, alojamiento.lon], 15);
    } catch (err) {
      console.error('Error al cargar las distancias:', err);
    }
  };

  const noches = Math.max(
    0,
    Math.round((new Date(filtros.fechaFin) - new Date(filtros.fechaInicio)) / (1000 * 60 * 60 * 24))
  );

  return (
    <div className="container-fluid py-4 px-3 px-md-5">
      <div className="row g-4">
        {/* Columna izquierda: filtros y resultados */}
        <div className="col-lg-4">
          <h3 className="fw-bold mb-1">Buscar en el mapa</h3>
          <p className="text-muted small">Haz clic en el mapa para elegir el punto de búsqueda.</p>

          {error && <div className="alert alert-danger py-2 small">{error}</div>}

          <form onSubmit={handleBuscar} className="card border-0 shadow-sm rounded-4 p-3 mb-3">
            <div className="row g-2 mb-2">
              <div className="col-6">
                <label className="form-label small text-muted mb-0">Latitud</label>
                <input type="number" step="any" name="lat" className="form-control form-control-sm" value={filtros.lat} onChange={handleChange} required />
              </div>
              <div className="col-6">
                <label className="form-label small text-muted mb-0">Longitud</label>
                <input type="number" step="any" name="lon" className="form-control form-control-sm" value={filtros.lon} onChange={handleChange} required />
              </div>
            </div>
            <label className="form-label small text-muted mb-0">Radio (metros)</label>
            <input type="number" name="radio" min="100" max="50000" className="form-control form-control-sm mb-2" value={filtros.radio} onChange={handleChange} required />
            <div className="row g-2 mb-2">
              <div className="col-6">
                <label className="form-label small text-muted mb-0">Llegada</label>
                <input type="date" name="fechaInicio" className="form-control form-control-sm" value={filtros.fechaInicio} onChange={handleChange} required />
              </div>
              <div className="col-6">
                <label className="form-label small text-muted mb-0">Salida</label>
                <input type="date" name="fechaFin" className="form-control form-control-sm" value={filtros.fechaFin} onChange={handleChange} required />
              </div>
            </div>
            <div className="row g-2 mb-3">
              <div className="col-6">
                <label className="form-label small text-muted mb-0">Huéspedes</label>
                <input type="number" name="huespedes" min="1" className="form-control form-control-sm" value={filtros.huespedes} onChange={handleChange} />
              </div>
              <div className="col-6">
                <label className="form-label small text-muted mb-0">Tipo</label>
                <select name="tipo" className="form-select form-select-sm" value={filtros.tipo} onChange={handleChange}>
                  <option value="">Todos</option>
                  <option value="Departamento">Departamento</option>
                  <option value="Casa">Casa</option>
                  <option value="Cabana">Cabaña</option>
                  <option value="Chalet">Chalet</option>
                </select>
              </div>
            </div>
            <button type="submit" className="btn btn-primary rounded-pill fw-semibold" style={{ backgroundColor: '#1668e3' }}>
              <i className="bi bi-search me-1"></i> Buscar
            </button>
          </form>

          {/* Capas del mapa */}
          <div className="d-flex flex-wrap gap-3 small mb-3">
            <label><input type="checkbox" className="form-check-input me-1" checked={capas.puntos} onChange={(e) => setCapas({ ...capas, puntos: e.target.checked })} />Puntos de interés</label>
            <label><input type="checkbox" className="form-check-input me-1" checked={capas.barrios} onChange={(e) => setCapas({ ...capas, barrios: e.target.checked })} />Barrios</label>
            <label><input type="checkbox" className="form-check-input me-1" checked={capas.zonas} onChange={(e) => setCapas({ ...capas, zonas: e.target.checked })} />Zonas restringidas</label>
          </div>

          {/* Resultados ordenados por distancia */}
          {resultados && (
            <>
              <h6 className="fw-bold">{resultados.total} alojamientos disponibles</h6>
              <div style={{ maxHeight: '40vh', overflowY: 'auto' }}>
                {resultados.features.map((f) => (
                  <div
                    key={f.properties.id_alojamiento}
                    className="card border-0 shadow-sm rounded-3 p-2 mb-2"
                    style={{ cursor: 'pointer' }}
                    onClick={() => verDetalle(f.properties)}
                  >
                    <div className="fw-semibold small">{f.properties.titulo}</div>
                    <div className="text-muted small">
                      {f.properties.tipo_alojamiento} · {f.properties.capacidad} pers. · {f.properties.barrio || f.properties.ciudad}
                    </div>
                    <div className="small">
                      <i className="bi bi-geo-alt me-1"></i>a {formatoDistancia(f.properties.distancia_m)} ·{' '}
                      <b>{formatoPesos(f.properties.precio_noche)}</b> / noche
                    </div>
                  </div>
                ))}
              </div>
            </>
          )}
        </div>

        {/* Columna derecha: mapa y ficha */}
        <div className="col-lg-8 position-relative">
          <div ref={divMapa} className="rounded-4 border" style={{ height: '75vh' }}></div>

          {detalle && (
            <div
              className="card border-0 shadow rounded-4 p-3 position-absolute"
              style={{ top: '10px', right: '20px', width: '340px', zIndex: 1000, maxHeight: '70vh', overflowY: 'auto' }}
            >
              <div className="d-flex justify-content-between">
                <h6 className="fw-bold mb-1">{detalle.alojamiento.titulo}</h6>
                <button className="btn-close" onClick={() => setDetalle(null)}></button>
              </div>
              <p className="text-muted small mb-2">
                {detalle.alojamiento.direccion} · {detalle.alojamiento.barrio || detalle.alojamiento.ciudad}
              </p>
              <p className="small mb-2">
                {formatoPesos(detalle.alojamiento.precio_noche)} / noche · Máx. {detalle.alojamiento.capacidad} pers.
              </p>

              <h6 className="fw-semibold small mt-2">Cercanía</h6>
              {detalle.distancias.length === 0 && <p className="small text-muted">Sin datos de cercanía.</p>}
              <ul className="small ps-3">
                {detalle.distancias.map((d) => (
                  <li key={d.categoria}>
                    {d.categoria}: {d.punto_interes} a <b>{formatoDistancia(d.distancia_m)}</b>
                  </li>
                ))}
              </ul>

              {noches > 0 && (
                <p className="small mb-2">
                  Estimado {noches} noche(s): <b>{formatoPesos(noches * detalle.alojamiento.precio_noche)}</b>
                </p>
              )}
              <button
                className="btn btn-primary btn-sm rounded-pill fw-semibold"
                style={{ backgroundColor: '#1668e3' }}
                onClick={() => onReservar(detalle.alojamiento)}
              >
                Reservar
              </button>
            </div>
          )}
        </div>
      </div>
    </div>
  );
}
