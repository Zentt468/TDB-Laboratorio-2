// src/components/MapaSelector.jsx
// Mapa pequeño para elegir la ubicación de un alojamiento con un clic.
// Muestra en rojo las zonas con restricción municipal (donde no se puede publicar).
import React, { useEffect, useRef } from 'react';
import { geoService } from '../services/geoService';

export default function MapaSelector({ lat, lon, onSeleccionar }) {
  const divMapa = useRef(null);
  const mapa = useRef(null);
  const marcador = useRef(null);

  // Crear el mapa una sola vez
  useEffect(() => {
    const L = window.L;
    const nuevoMapa = L.map(divMapa.current).setView([-33.0245, -71.5518], 12);
    L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png', {
      maxZoom: 19,
      attribution: '&copy; OpenStreetMap',
    }).addTo(nuevoMapa);

    nuevoMapa.on('click', (e) => {
      onSeleccionar(Number(e.latlng.lat.toFixed(6)), Number(e.latlng.lng.toFixed(6)));
    });

    geoService.getZonasRestringidas()
      .then((zonas) => {
        L.geoJSON(zonas, {
          style: { color: '#dc2626', weight: 2, fillOpacity: 0.25 },
          onEachFeature: (feature, capa) => capa.bindTooltip(`Zona restringida: ${feature.properties.nombre}`),
        }).addTo(nuevoMapa);
      })
      .catch((err) => console.error('Error al cargar las zonas restringidas:', err));

    mapa.current = nuevoMapa;
    return () => {
      nuevoMapa.remove();
      mapa.current = null;
      marcador.current = null;
    };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  // Mover el marcador cuando cambia la ubicación elegida
  useEffect(() => {
    if (!mapa.current || lat === '' || lon === '' || lat === null || lon === null) return;
    const L = window.L;
    if (marcador.current) {
      marcador.current.setLatLng([lat, lon]);
    } else {
      marcador.current = L.marker([lat, lon]).addTo(mapa.current);
    }
  }, [lat, lon]);

  return <div ref={divMapa} className="rounded-3 border" style={{ height: '300px' }}></div>;
}
