const test = require('node:test');
const assert = require('node:assert/strict');
const catalogosUI = require('../assets/js/catalogos-ui.js');

test('carga valores desde el endpoint y construye opciones seleccionables', async function () {
  const llamadas = [];
  const respuestaBackend = await catalogosUI.cargarDesdeBackend(
    async function (url, opciones) {
      llamadas.push({ url: url, opciones: opciones });
      return { ok: true, json: async function () { return ['Fulbito', 'Fútbol']; } };
    },
    'http://localhost:8080/api',
    'deportes'
  );

  const opciones = catalogosUI.crearOpciones(respuestaBackend, 'futbol');

  assert.equal(llamadas[0].url, 'http://localhost:8080/api/catalogos/deportes');
  assert.deepEqual(llamadas[0].opciones, { credentials: 'include' });
  assert.equal(opciones,
    '<option value="Fulbito">Fulbito</option><option value="Fútbol" selected>Fútbol</option>');
});

test('rechaza respuestas de catálogo mal formadas en vez de generar opciones vacías', function () {
  assert.throws(function () {
    catalogosUI.crearOpciones({ valores: ['Tenis'] }, '', null);
  }, /lista de textos/);
  assert.throws(function () {
    catalogosUI.crearOpciones(['Tenis', ''], '', null);
  }, /lista de textos/);
});

test('escapa valores del catálogo al generar HTML de opciones', function () {
  assert.equal(catalogosUI.crearOpciones(['<script>'], '', null),
    '<option value="&lt;script&gt;">&lt;script&gt;</option>');
});
