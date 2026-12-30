import axiosClient from '../api/axiosClient';

// Servicios espaciales del Laboratorio 2 (PostGIS). Las respuestas de mapas vienen en GeoJSON.
export const geoService = {
  // alojamientos con ubicación (GeoJSON)
  getAlojamientosGeoJson: async () => {
    const response = await axiosClient.get('/alojamientos/geojson');
    return response.data;
  },

  // búsqueda por punto + radio + fechas, ordenada por distancia (GeoJSON)
  buscarCercanos: async ({ lat, lon, radio, fechaInicio, fechaFin, huespedes, tipo }) => {
    const response = await axiosClient.get('/alojamientos/cercanos', {
      params: { lat, lon, radio, fechaInicio, fechaFin, huespedes, tipo },
    });
    return response.data;
  },

  // distancias al metro, playa y museo más cercanos (procedimiento almacenado)
  getDistancias: async (idAlojamiento) => {
    const response = await axiosClient.get(`/alojamientos/${idAlojamiento}/distancias`);
    return response.data;
  },

  // precio sugerido según alojamientos similares a 1 km
  getPrecioSugerido: async ({ tipo, capacidad, lat, lon }) => {
    const response = await axiosClient.get('/alojamientos/precio-sugerido', {
      params: { tipo, capacidad, lat, lon },
    });
    return response.data;
  },

  // publicar un alojamiento con ubicación (puede rechazarlo el trigger de zonificación)
  publicarConUbicacion: async (alojamientoData) => {
    const response = await axiosClient.post('/alojamientos/con-ubicacion', alojamientoData);
    return response.data;
  },

  // capas del mapa (GeoJSON)
  getPuntosInteres: async () => {
    const response = await axiosClient.get('/geo/puntos-interes');
    return response.data;
  },

  getBarrios: async () => {
    const response = await axiosClient.get('/geo/barrios');
    return response.data;
  },

  getZonasRestringidas: async () => {
    const response = await axiosClient.get('/geo/zonas-restringidas');
    return response.data;
  },

  // vista materializada de presión turística
  getMesesPresion: async () => {
    const response = await axiosClient.get('/geo/presion-turistica/meses');
    return response.data;
  },

  getPresionTuristica: async (mes) => {
    const response = await axiosClient.get('/geo/presion-turistica', { params: { mes } });
    return response.data;
  },

  refrescarPresion: async () => {
    const response = await axiosClient.post('/geo/presion-turistica/refrescar');
    return response.data;
  },

  recalcularDistancias: async () => {
    const response = await axiosClient.post('/geo/distancias/recalcular');
    return response.data;
  },
};
