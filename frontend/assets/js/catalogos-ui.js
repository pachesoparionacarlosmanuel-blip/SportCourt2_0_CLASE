(function (root) {
  const HTML_ESCAPES = { '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' };

  function escapar(valor) {
    return String(valor).replace(/[&<>"']/g, function (caracter) {
      return HTML_ESCAPES[caracter];
    });
  }

  function leerValores(respuesta) {
    if (!Array.isArray(respuesta)
      || respuesta.some(function (valor) { return typeof valor !== 'string' || !valor.trim(); })) {
      throw new Error('La respuesta del catálogo debe ser una lista de textos no vacíos.');
    }
    return respuesta.map(function (valor) { return valor.trim(); });
  }

  function crearOpciones(respuesta, seleccionado, etiqueta) {
    const valores = leerValores(respuesta);
    const seleccionadoNormalizado = normalizar(seleccionado);
    return valores.map(function (valor) {
      const selected = seleccionadoNormalizado === normalizar(valor) ? ' selected' : '';
      const texto = etiqueta ? etiqueta(valor) : valor;
      return '<option value="' + escapar(valor) + '"' + selected + '>' + escapar(texto) + '</option>';
    }).join('');
  }

  async function cargarDesdeBackend(fetcher, apiUrl, nombre) {
    const respuesta = await fetcher(apiUrl + '/catalogos/' + encodeURIComponent(nombre), {
      credentials: 'include'
    });
    if (!respuesta.ok) {
      throw new Error('No se pudo cargar el catálogo ' + nombre + ' del backend.');
    }
    return leerValores(await respuesta.json());
  }

  function normalizar(valor) {
    return String(valor || '').normalize('NFD').replace(/[\u0300-\u036f]/g, '').toLowerCase();
  }

  const api = Object.freeze({
    leerValores: leerValores,
    crearOpciones: crearOpciones,
    cargarDesdeBackend: cargarDesdeBackend
  });
  root.SportCourtCatalogosUI = api;
  if (typeof module !== 'undefined' && module.exports) {
    module.exports = api;
  }
})(globalThis);
