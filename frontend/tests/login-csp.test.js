const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const test = require('node:test');

const loginHtml = fs.readFileSync(path.join(__dirname, '..', 'login.html'), 'utf8');
const appJs = fs.readFileSync(path.join(__dirname, '..', 'assets', 'js', 'app.js'), 'utf8');

test('login mantiene CSP sin scripts ni manejadores inline', function () {
  assert.match(loginHtml, /script-src 'self'/);
  assert.doesNotMatch(loginHtml, /\son[a-z]+\s*=/i);

  const scripts = [...loginHtml.matchAll(/<script\b([^>]*)>([\s\S]*?)<\/script>/gi)];
  assert.equal(scripts.length, 1);
  assert.match(scripts[0][1], /\bsrc=["']assets\/js\/app\.js["']/i);
  assert.equal(scripts[0][2].trim(), '');
  assert.match(appJs, /loginForm\.addEventListener\('submit'/);
  assert.doesNotMatch(loginHtml, /visual-stats|2,400\+|98%|Canchas premium|#1 Complejo/i);
  assert.doesNotMatch(loginHtml, /social-row|social-btn|Google|Facebook/i);
  assert.match(loginHtml, /Gestión deportiva/);
  assert.match(loginHtml, /Consulta canchas y clases/);
});

test('login muestra el mismo mensaje neutro ante cualquier rechazo de autenticación', function () {
  const mensaje =
    'No se pudo iniciar sesión. Verifica tu usuario y contraseña. Si necesitas ayuda para acceder, comunícate con el administrador de SportCourt.';
  assert.ok(appJs.includes(`'${mensaje}'`));
  assert.match(appJs, /if \(!respuesta\.ok\) \{\s*alert\(MENSAJE_LOGIN_FALLIDO\);/);
  assert.doesNotMatch(appJs, /alert\(usuario\.message/);
});
