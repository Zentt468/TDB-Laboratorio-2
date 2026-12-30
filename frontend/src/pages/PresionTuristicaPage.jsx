// src/pages/PresionTuristicaPage.jsx
// Mapa de "Presión Turística por Barrio" (vista materializada mv_presion_turistica_barrio)
import React, { useState, useEffect, useRef } from 'react';
import { geoService } from '../services/geoService';

// Color del barrio según el porcentaje de ocupación del mes
const colorOcupacion = (pct) => {
  if (pct > 20) return '#800026';
  if (pct > 10) return '#e31a1c';
  if (pct > 5) return '#fd8d3c';
  if (pct > 2) return '#fed976';
  return '#ffffcc';
};

export default function PresionTuristicaPage({ esAdmin, onVolverHome }) {
  const [meses, setMeses] = useState([]);
  const [mes, setMes] = useState('');
  const [barrios, setBarrios] = useState([]);
  const [mensaje, setMensaje] = useState('');
  const [error, setError] = useState('');

  const divMapa = useRef(null);
  const mapa = useRef(null);
  const capaBarrios = useRef(null);

  // Crear el mapa una sola vez
  useEffect(() => {
    const L = window.L;
    const nuevoMapa = L.map(divMapa.current).setView([-33.02, -71.58], 12);
    L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', {
      maxZoom: 19,
      attribution: '&copy; OpenStreetMap',
    }).addTo(nuevoMapa);
    capaBarrios.current = L.layerGroup().addTo(nuevoMapa);
    mapa.current = nuevoMapa;

    return () => {
      nuevoMapa.remove();
      mapa.current = null;
    };
  }, []);

  // Cargar los meses disponibles en la vista
  const cargarMeses = async () => {
    try {
      const lista = await geoService.getMesesPresion();
      setMeses(lista);
      if (lista.length > 0) {
        setMes((actual) => (actual && lista.includes(actual) ? actual : lista[lista.length - 1]));
      }
      setError('');
    } catch (err) {
      console.error('Error al cargar los meses:', err);
      setError('No tienes permisos para ver esta sección o hubo un fallo en el servidor.');
    }
  };

  useEffect(() => {
    cargarMeses();
  }, []);

  // Cada vez que cambia el mes, se pinta el mapa con los datos de la vista
  useEffect(() => {
    if (!mes) return;
    const cargar = async () => {
      try {
        const geojson = await geoService.getPresionTuristica(mes);
        setBarrios(geojson.features.map((f) => f.properties));

        const L = window.L;
        capaBarrios.current.clearLayers();
        const capa = L.geoJSON(geojson, {
          style: (feature) => ({
            color: '#555',
            weight: 1,
            fillColor: colorOcupacion(feature.properties.ocupacion_pct),
            fillOpacity: 0.7,
          }),
          onEachFeature: (feature, poligono) => {
            const p = feature.properties;
            poligono.bindTooltip(
              `<b>${p.barrio}</b><br>Alojamientos activos: ${p.alojamientos_activos}` +
              `<br>Noches reservadas: ${p.noches_reservadas}<br>Ocupación: ${p.ocupacion_pct}%`
            );
          },
        });
        capaBarrios.current.addLayer(capa);
      } catch (err) {
        console.error('Error al cargar la presión turística:', err);
      }
    };
    cargar();
  }, [mes]);

  // Botones de administración
  const accionAdmin = async (accion) => {
    try {
      const respuesta = accion === 'refrescar'
        ? await geoService.refrescarPresion()
        : await geoService.recalcularDistancias();
      setMensaje(respuesta.mensaje);
      await cargarMeses();
    } catch (err) {
      setMensaje(err.response?.data?.error || 'No se pudo completar la acción.');
    }
  };

  return (
    <div className="container-fluid py-4 px-3 px-md-5">
      <div className="d-flex justify-content-between align-items-center mb-3">
        <div>
          <h2 className="fw-bold mb-1">Presión turística por barrio</h2>
          <p className="text-muted small mb-0">
            Alojamientos activos y ocupación mensual por polígono de barrio (vista materializada)
          </p>
        </div>
        <button className="btn btn-outline-secondary rounded-pill btn-sm px-3" onClick={onVolverHome}>
          Volver al Inicio
        </button>
      </div>

      {error && <div className="alert alert-danger py-2 small">{error}</div>}
      {mensaje && <div className="alert alert-success py-2 small">{mensaje}</div>}

      <div className="row g-4">
        <div className="col-lg-4">
          <label className="form-label fw-semibold small text-muted">Mes</label>
          <select className="form-select mb-3" value={mes} onChange={(e) => setMes(e.target.value)}>
            {meses.map((m) => (
              <option key={m} value={m}>{m}</option>
            ))}
          </select>

          <div className="table-responsive">
            <table className="table table-sm small align-middle">
              <thead>
                <tr><th>Barrio</th><th>Activos</th><th>Noches</th><th>Ocupación</th></tr>
              </thead>
              <tbody>
                {barrios.map((b) => (
                  <tr key={b.id_barrio}>
                    <td>{b.barrio}<div className="text-muted" style={{ fontSize: '0.75rem' }}>{b.comuna}</div></td>
                    <td>{b.alojamientos_activos}</td>
                    <td>{b.noches_reservadas}</td>
                    <td>
                      <span
                        className="badge"
                        style={{ backgroundColor: colorOcupacion(b.ocupacion_pct), color: b.ocupacion_pct > 10 ? 'white' : '#212529' }}
                      >
                        {b.ocupacion_pct}%
                      </span>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>

          {esAdmin && (
            <div className="d-grid gap-2">
              <button className="btn btn-outline-primary rounded-pill btn-sm" onClick={() => accionAdmin('refrescar')}>
                <i className="bi bi-arrow-clockwise me-1"></i> Refrescar vista materializada
              </button>
              <button className="btn btn-outline-primary rounded-pill btn-sm" onClick={() => accionAdmin('distancias')}>
                <i className="bi bi-geo me-1"></i> Recalcular distancias a puntos de interés
              </button>
            </div>
          )}
        </div>

        <div className="col-lg-8">
          <div ref={divMapa} className="rounded-4 border" style={{ height: '70vh' }}></div>
          <div className="small mt-2 d-flex gap-2 align-items-center">
            Ocupación:
            <span className="px-2 border" style={{ background: '#ffffcc' }}>0-2%</span>
            <span className="px-2 border" style={{ background: '#fed976' }}>&gt;2%</span>
            <span className="px-2 border" style={{ background: '#fd8d3c' }}>&gt;5%</span>
            <span className="px-2 border" style={{ background: '#e31a1c', color: 'white' }}>&gt;10%</span>
            <span className="px-2 border" style={{ background: '#800026', color: 'white' }}>&gt;20%</span>
          </div>
        </div>
      </div>
    </div>
  );
}
