const assert = require('node:assert/strict');
const test = require('node:test');
const presentation = require('../assets/js/court-presentation.js');

test('normaliza etiquetas, iconos e imágenes de respaldo de nuevos deportes', function () {
  assert.deepEqual(presentation.presentacion('voley'), {
    label: 'Vóley',
    icon: '🏐',
    image: 'https://images.unsplash.com/photo-1771909713106-86b9a412964a?auto=format&fit=crop&w=1200&h=500&q=85',
    fallback: 'assets/images/court-volleyball.svg'
  });
  assert.deepEqual(presentation.presentacion('BASQUET'), {
    label: 'Básquet',
    icon: '🏀',
    image: 'https://images.unsplash.com/photo-1546519638-68e109498ffc?auto=format&fit=crop&w=1200&h=500&q=85',
    fallback: 'assets/images/court-basketball.svg'
  });
  assert.deepEqual(presentation.presentacion('pádel'), {
    label: 'Pádel',
    icon: '🎾',
    image: 'https://images.unsplash.com/photo-1770230901556-4e1c0bacfb09?auto=format&fit=crop&w=1200&h=500&q=85',
    fallback: 'assets/images/court-padel.svg'
  });
});

test('normaliza filtros equivalentes con y sin tilde', function () {
  assert.equal(presentation.normalizar('Básquet'), presentation.normalizar('basquet'));
  assert.equal(presentation.normalizar('Pádel'), presentation.normalizar('padel'));
  assert.equal(presentation.normalizar('Vóley'), presentation.normalizar('voley'));
});
