(function () {
  const API_URL = 'http://localhost:8080/api';
  const receipt = document.getElementById('receipt');
  const printButton = document.getElementById('print-receipt');
  const paymentId = new URLSearchParams(window.location.search).get('id');
  const HTML_ESCAPES = { '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' };
  function escapeHtml(value) {
    return String(value == null ? '' : value).replace(/[&<>"']/g, function (ch) { return HTML_ESCAPES[ch]; });
  }
  function field(label, value) {
    return '<div class="receipt-field"><span>' + escapeHtml(label) + '</span><strong>' +
      escapeHtml(value || '—') + '</strong></div>';
  }
  function fecha(value) {
    return value ? new Date(value).toLocaleString('es-PE') : '—';
  }
  async function load() {
    if (!paymentId || !/^\d+$/.test(paymentId)) {
      receipt.textContent = 'No se indicó un comprobante válido.';
      return;
    }
    try {
      const response = await fetch(API_URL + '/pagos/' + encodeURIComponent(paymentId), { credentials: 'include' });
      if (!response.ok) throw new Error(response.status === 403 ? 'No tienes permiso para consultar este comprobante.' : 'No se pudo cargar el comprobante.');
      const p = await response.json();
      const detail = p.tipoOperacion === 'RESERVA'
        ? [
          field('Cliente', p.cliente), field('Correo', p.email),
          field('Cancha', p.concepto), field('Fecha reservada', p.fechaOperacion),
          field('Horario', p.horaInicio + ' – ' + p.horaFin), field('Código de reserva', p.reservaId)
        ].join('')
        : [
          field('Cliente', p.cliente), field('Correo', p.email),
          field('Clase', p.concepto), field('Profesor', p.profesor),
          field('Horario', p.horarioClase), field('Fecha de inscripción', p.fechaOperacion),
          field('Estado de inscripción', p.estadoOperacion)
        ].join('');
      receipt.innerHTML =
        '<header class="receipt-header"><div><div class="receipt-brand">SportCourt Perú</div><div>Comprobante interno de ' +
        escapeHtml(p.tipoOperacion === 'RESERVA' ? 'reserva de cancha' : 'inscripción a clase') +
        '</div></div><div class="receipt-code">Código único<br>' + escapeHtml(p.codigo) + '</div></header>' +
        '<div class="receipt-grid">' + detail +
        field('Método de pago', p.metodo) +
        field('Número de operación Yape', p.numeroOperacion) +
        field('Estado del pago', p.estado) +
        field('Estado de la operación', p.estadoOperacion) +
        field('Fecha/hora de envío de pago', fecha(p.fechaPago)) +
        field('Validado por', p.administradorValidador) +
        field('Fecha de validación', fecha(p.validadoEn)) +
        field('Fecha de emisión', fecha(p.emitidoEn)) + '</div>' +
        '<div class="receipt-total"><span>Importe</span><span>S/ ' + Number(p.importe).toFixed(2) + '</span></div>' +
        (p.motivoRechazo ? '<p>Observación administrativa: ' + escapeHtml(p.motivoRechazo) + '</p>' : '') +
        '<p>El estado refleja la validación manual registrada por SportCourt; la carga de una imagen no constituye confirmación bancaria.</p>';
      printButton.disabled = false;
      printButton.addEventListener('click', function () { window.print(); });
    } catch (error) {
      receipt.textContent = error.message || 'No se pudo cargar el comprobante.';
    }
  }
  load();
}());
