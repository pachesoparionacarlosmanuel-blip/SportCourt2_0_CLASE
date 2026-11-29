(function (root) {
  const SPORTS = Object.freeze({
    fulbito: Object.freeze({ label: 'Fulbito', icon: '⚽', fallback: 'assets/images/court-fallback.svg' }),
    futbol: Object.freeze({ label: 'Fútbol', icon: '🏟️', fallback: 'assets/images/court-fallback.svg' }),
    tenis: Object.freeze({ label: 'Tenis', icon: '🎾', fallback: 'assets/images/court-fallback.svg' }),
    piscina: Object.freeze({ label: 'Piscina', icon: '🏊', fallback: 'assets/images/court-fallback.svg' }),
    voley: Object.freeze({
      label: 'Vóley',
      icon: '🏐',
      image: 'https://images.unsplash.com/photo-1771909713106-86b9a412964a?auto=format&fit=crop&w=1200&h=500&q=85',
      fallback: 'assets/images/court-volleyball.svg'
    }),
    voleibol: Object.freeze({
      label: 'Vóley',
      icon: '🏐',
      image: 'https://images.unsplash.com/photo-1771909713106-86b9a412964a?auto=format&fit=crop&w=1200&h=500&q=85',
      fallback: 'assets/images/court-volleyball.svg'
    }),
    basquet: Object.freeze({
      label: 'Básquet',
      icon: '🏀',
      image: 'https://images.unsplash.com/photo-1546519638-68e109498ffc?auto=format&fit=crop&w=1200&h=500&q=85',
      fallback: 'assets/images/court-basketball.svg'
    }),
    basketball: Object.freeze({
      label: 'Básquet',
      icon: '🏀',
      image: 'https://images.unsplash.com/photo-1546519638-68e109498ffc?auto=format&fit=crop&w=1200&h=500&q=85',
      fallback: 'assets/images/court-basketball.svg'
    }),
    padel: Object.freeze({
      label: 'Pádel',
      icon: '🎾',
      image: 'https://images.unsplash.com/photo-1770230901556-4e1c0bacfb09?auto=format&fit=crop&w=1200&h=500&q=85',
      fallback: 'assets/images/court-padel.svg'
    })
  });

  function normalizar(valor) {
    return String(valor || '').normalize('NFD').replace(/[\u0300-\u036f]/g, '').toLowerCase();
  }

  function presentacion(valor) {
    const key = normalizar(valor);
    return SPORTS[key] || {
      label: String(valor || ''),
      icon: '🏟️',
      image: '',
      fallback: 'assets/images/court-fallback.svg'
    };
  }

  const api = Object.freeze({ normalizar: normalizar, presentacion: presentacion });
  root.SportCourtCourtPresentation = api;
  if (typeof module !== 'undefined' && module.exports) {
    module.exports = api;
  }
})(globalThis);
