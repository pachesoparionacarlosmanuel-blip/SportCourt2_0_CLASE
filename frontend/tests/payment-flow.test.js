const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');

const root = path.join(__dirname, '..');

test('comprobante muestra impresión PDF, retorno y aviso de uso interno', () => {
  const html = fs.readFileSync(path.join(root, 'comprobante.html'), 'utf8');
  const script = fs.readFileSync(path.join(root, 'assets', 'js', 'comprobante.js'), 'utf8');
  const styles = fs.readFileSync(path.join(root, 'assets', 'css', 'comprobante.css'), 'utf8');
  const app = fs.readFileSync(path.join(root, 'assets', 'js', 'app.js'), 'utf8');
  assert.match(html, /print-receipt/);
  assert.match(html, /reservas\.html/);
  assert.match(html, /no es factura ni boleta electrónica autorizada por SUNAT/i);
  assert.match(script, /window\.print\(\)/);
  assert.match(script, /\/pagos\//);
  assert.match(styles, /@media print/);
  assert.match(app, /payment \? '<a class="button-secondary" href="comprobante\.html\?id=/);
  assert.match(app, /pago \? '<p>Importe:[\s\S]*?comprobante\.html\?id=/);
});

test('panel admin contiene revisión manual de Yape y sección de inscripciones', () => {
  const html = fs.readFileSync(path.join(root, 'admin.html'), 'utf8');
  const script = fs.readFileSync(path.join(root, 'assets', 'js', 'app.js'), 'utf8');
  assert.match(html, /Pagos Yape/);
  assert.match(html, /admin-payments-body/);
  assert.match(html, /admin-enrollments-body/);
  assert.match(script, /\/pagos\/pendientes/);
  assert.match(script, /confirm-payment-btn/);
  assert.match(script, /reject-payment-btn/);
});

test('formulario de pago advierte que enviar la evidencia no confirma el pago', () => {
  const script = fs.readFileSync(path.join(root, 'assets', 'js', 'app.js'), 'utf8');
  assert.match(script, /El envío de la imagen no confirma el pago/);
  assert.match(script, /config\.numero/);
  assert.match(script, /config\.destinatario/);
  assert.match(script, /QR oficial no disponible/);
  assert.match(script, /No se pudo cargar el QR oficial/);
  assert.match(script, /Boolean\(config\.qrDisponible\) \|\| tieneTelefono/);
  assert.match(script, /No hay QR ni número de recepción configurados/);
  assert.match(script, /verifica que el destinatario mostrado coincida en tu aplicación Yape/i);
  assert.match(script, /pago\.estado === 'PENDIENTE' \|\| pago\.estado === 'RECHAZADO'/);
  assert.match(script, /Reenviar comprobante Yape/);
  assert.match(script, /\/evidencia/);
  assert.match(script, /name="comprobante"/);
  assert.match(script, /name="numeroOperacion"/);
});
