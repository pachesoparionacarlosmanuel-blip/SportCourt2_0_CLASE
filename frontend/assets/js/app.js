const API_URL = 'http://localhost:8080/api';

// Escapa texto antes de interpolarlo en innerHTML (tanto en contenido como
// en atributos value="..."): sin esto, un nombre de cancha/clase/usuario
// guardado en MySQL con HTML dentro se inyecta tal cual en la página.
const HTML_ESCAPES = { '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' };
function escapeHtml(value) {
  return String(value ?? '').replace(/[&<>"']/g, function (ch) { return HTML_ESCAPES[ch]; });
}

// Lee el cuerpo de error del backend ({message: ...}) y devuelve un mensaje
// legible para el usuario; si no se puede leer, usa el mensaje por defecto.
async function parseApiError(respuesta, mensajePorDefecto) {
  try {
    const data = await respuesta.json();
    return (data && data.message) ? data.message : mensajePorDefecto;
  } catch (error) {
    return mensajePorDefecto;
  }
}

// Formato de correo según el rol (misma regla que UsuarioService).
// Solo mejora la experiencia: la validación real la hace el backend.
// Usuario: cualquier correo con formato válido (sin lista cerrada de
// dominios), excepto el dominio reservado de administradores.
const EMAIL_USUARIO_RE = /^(?=.{3,150}$)[A-Za-z0-9_%+-]+(\.[A-Za-z0-9_%+-]+)*@([A-Za-z0-9]([A-Za-z0-9-]*[A-Za-z0-9])?\.)+[A-Za-z]{2,}$/;
const DOMINIO_ADMIN_RE = /@(.+\.)?sportcourt\.com\.pe$/i;
const EMAIL_ADMIN_RE = /^[A-Z][a-z]+[A-Z][a-z]+_Administrador@sportcourt\.com\.pe$/i;
function normalizarPerfilUI(perfil) {
  const valor = String(perfil || '').trim().toUpperCase();
  if (valor === 'ADMIN') return 'ADMIN';
  if (valor === 'CLIENTE' || valor === 'USUARIO') return 'CLIENTE';
  return 'invitado';
}

function validarEmailSegunRol(email, rol) {
  const valor = String(email || '').trim();
  if (normalizarPerfilUI(rol) === 'ADMIN') {
    return EMAIL_ADMIN_RE.test(valor)
      ? ''
      : 'El correo de un administrador debe tener el formato PrimerNombrePrimerApellido_Administrador@sportcourt.com.pe (ej.: CarlosPacheco_Administrador@sportcourt.com.pe)';
  }
  if (!EMAIL_USUARIO_RE.test(valor)) return 'El correo no tiene un formato válido';
  if (DOMINIO_ADMIN_RE.test(valor)) return 'El dominio @sportcourt.com.pe está reservado para administradores';
  return '';
}

// Confirma que la respuesta de la API tenga la forma esperada (array) antes
// de usarla en .map/.find/.some; evita romper la página si el backend
// devuelve un error inesperado o cambia de forma.
function asArray(valor, contexto) {
  if (Array.isArray(valor)) return valor;
  console.error('Respuesta de API con forma inesperada (se esperaba un array): ' + contexto, valor);
  return [];
}

function claveCatalogo(valor) {
  return String(valor || '').normalize('NFD').replace(/[\u0300-\u036f]/g, '').toLowerCase();
}

const etiquetasDeporte = {
  fulbito: '⚽ Fulbito',
  futbol: '🏟️ Fútbol',
  tenis: '🎾 Tenis',
  piscina: '🏊 Piscina',
  voley: '🏐 Vóley',
  voleibol: '🏐 Vóley',
  basquet: '🏀 Básquet',
  basketball: '🏀 Básquet',
  padel: '🎾 Pádel'
};

function etiquetaDeporte(valor) {
  const normalizado = claveCatalogo(valor);
  const presentation = window.SportCourtCourtPresentation.presentacion(valor);
  return etiquetasDeporte[normalizado] || (presentation.icon + ' ' + presentation.label);
}

async function cargarCatalogoDesdeAPI(nombre) {
  return window.SportCourtCatalogosUI.cargarDesdeBackend(fetch, API_URL, nombre);
}

// Adapta una ClaseDTO del backend (id, name, icon, level, schedule,
// professor, price, slots) al formato que usa el frontend.
function mapClaseDesdeAPI(c) {
  return {
    id: String(c.id),
    name: c.name || '',
    icon: c.icon || '⚽',
    level: c.level || '',
    schedule: c.schedule || '',
    professor: c.professor || '',
    price: Number(c.price ?? 0),
    slots: Number(c.slots ?? 0)
  };
}

async function cargarCanchasDesdeAPI() {
  try {
    const respuesta = await fetch(API_URL + '/canchas', {
      credentials: 'include'
    });

    if (!respuesta.ok) {
      throw new Error('Error HTTP: ' + respuesta.status);
    }

    const canchas = await respuesta.json();

    return asArray(canchas, 'GET /canchas');

  } catch (error) {
    console.error('Error al conectar con el backend:', error);
    return [];
  }
}
// =================================================
// ROLES: helpers compartidos por todas las páginas
// =================================================
function getRole() {
  return normalizarPerfilUI(localStorage.getItem('sportcourt_role'));
}
function getUserName() {
  return localStorage.getItem('sportcourt_user_name') || 'Invitado';
}

function getCsrfToken() {
  const cookie = document.cookie
    .split('; ')
    .find(row => row.startsWith('XSRF-TOKEN='));

  return cookie ? decodeURIComponent(cookie.split('=')[1]) : null;
}

// La cookie XSRF-TOKEN solo se planta cuando algo resuelve el CsrfToken en el
// backend (carga diferida de Spring Security). Antes de la primera petición
// que modifica datos hay que pedir GET /csrf para obtenerla.
async function getCsrfTokenAsync() {
  const token = getCsrfToken();
  if (token) return token;

  try {
    await fetch(API_URL + '/csrf', { credentials: 'include' });
  } catch (error) {
    console.error('No se pudo obtener el token CSRF:', error);
  }

  return getCsrfToken();
}

async function abrirDialogoPagoYape(pagoId) {
  const [pagoResponse, configResponse] = await Promise.all([
    fetch(API_URL + '/pagos/' + encodeURIComponent(pagoId), { credentials: 'include' }),
    fetch(API_URL + '/pagos/configuracion', { credentials: 'include' })
  ]);
  if (!pagoResponse.ok || !configResponse.ok) {
    throw new Error('No se pudo cargar la información del pago.');
  }
  const pago = await pagoResponse.json();
  const config = await configResponse.json();
  const tieneTelefono = typeof config.numero === 'string' && config.numero.trim().length > 0;
  const tieneMedioRecepcion = Boolean(config.qrDisponible) || tieneTelefono;
  const modal = document.createElement('div');
  modal.className = 'reservation-modal open';
  modal.setAttribute('aria-hidden', 'false');
  modal.innerHTML =
    '<section class="reservation-modal-card" role="dialog" aria-modal="true" aria-labelledby="yape-payment-title">' +
    '<button class="modal-close" type="button" aria-label="Cerrar">&times;</button>' +
    '<div class="reservation-modal-header"><span class="modal-icon">💜</span><div><h2 id="yape-payment-title">Pago con Yape</h2>' +
    '<p>' + escapeHtml(pago.concepto) + ' · Código ' + escapeHtml(pago.codigo) + '</p></div></div>' +
    '<p><strong>Importe exacto: S/ ' + Number(pago.importe).toFixed(2) + '</strong></p>' +
    '<p>Método de pago: <label><input type="radio" checked disabled> Yape</label></p>' +
    '<div class="yape-instructions"><p>' + escapeHtml(config.instrucciones) + '</p>' +
    (config.destinatario ? '<p>Destinatario Yape: <strong>' + escapeHtml(config.destinatario) + '</strong></p>' :
      '<p class="reservation-feedback">El nombre oficial del destinatario Yape no está configurado. Verifícalo con el administrador antes de transferir.</p>') +
    (tieneMedioRecepcion
      ? (config.qrDisponible
        ? '<p>Opción 1: escanea el QR oficial.</p><img class="yape-qr" alt="QR oficial de Yape">'
        : '<p class="reservation-feedback">QR oficial no disponible' +
          (config.mensajeQr ? ': ' + escapeHtml(config.mensajeQr) : '') +
          '. Puedes utilizar el número de celular configurado.</p>') +
        (tieneTelefono
          ? '<p>' + (config.qrDisponible ? 'Opción 2: utiliza el número' : 'Opción: utiliza el número') +
            ' de celular <strong>' + escapeHtml(config.numero) + '</strong>.</p>'
          : '<p class="reservation-feedback">Número de celular no configurado; puedes escanear el QR oficial.</p>')
      : '<p class="reservation-feedback" role="alert">No hay QR ni número de recepción configurados. No puedes continuar hasta que el administrador habilite al menos un medio de pago.</p>') +
    '<p>Antes de transferir, verifica que el destinatario mostrado coincida en tu aplicación Yape.</p></div>' +
    (pago.estado === 'PENDIENTE' || pago.estado === 'RECHAZADO'
      ? (tieneMedioRecepcion
        ? (pago.estado === 'RECHAZADO'
          ? '<p>El comprobante anterior fue rechazado. Revisa la observación y vuelve a enviar tus datos.</p>' +
            (pago.motivoRechazo ? '<p>Motivo: ' + escapeHtml(pago.motivoRechazo) + '</p>' : '') : '') +
          '<form class="yape-proof-form"><div class="reservation-field"><label for="yape-operation-number">Número de operación</label>' +
          '<input id="yape-operation-number" name="numeroOperacion" maxlength="80" required></div>' +
          '<div class="reservation-field"><label for="yape-proof-file">Imagen del comprobante (PNG/JPEG, hasta 5 MB)</label>' +
          '<input id="yape-proof-file" name="comprobante" type="file" accept="image/png,image/jpeg" required></div>' +
          '<p class="reservation-feedback" role="alert"></p><button class="confirm-reservation-btn" type="submit">' +
          (pago.estado === 'RECHAZADO' ? 'Reenviar comprobante para validación' : 'Enviar para validación') +
          '</button></form>'
        : '')
      : '<p>Estado del pago: <strong>' + escapeHtml(pago.estado) + '</strong></p>') +
    '<a class="button-secondary" href="comprobante.html?id=' + encodeURIComponent(pago.id) + '">Ver comprobante imprimible</a>' +
    '<a class="button-secondary" href="reservas.html">Volver a mis operaciones</a>' +
    '</section>';
  document.body.appendChild(modal);
  const close = function () { modal.remove(); };
  modal.querySelector('.modal-close').addEventListener('click', close);
  modal.addEventListener('click', function (event) { if (event.target === modal) close(); });

  if (config.qrDisponible) {
    const qrImage = modal.querySelector('.yape-qr');
    const mostrarErrorQr = function () {
      if (!qrImage || !qrImage.isConnected) return;
      const message = document.createElement('p');
      message.className = 'reservation-feedback';
      message.textContent = 'No se pudo cargar el QR oficial. No transfieras hasta solicitar los datos al administrador.';
      qrImage.replaceWith(message);
    };
    try {
      const qrResponse = await fetch(API_URL + '/pagos/yape/qr', { credentials: 'include' });
      if (!qrResponse.ok) throw new Error('No se pudo cargar el QR oficial.');
      const qrBlob = await qrResponse.blob();
      const reader = new FileReader();
      reader.onload = function () {
        if (qrImage && qrImage.isConnected) qrImage.src = reader.result;
      };
      reader.onerror = mostrarErrorQr;
      reader.readAsDataURL(qrBlob);
    } catch (error) {
      mostrarErrorQr();
    }
  }

  const form = modal.querySelector('.yape-proof-form');
  if (form) {
    form.addEventListener('submit', async function (event) {
      event.preventDefault();
      const submit = form.querySelector('[type="submit"]');
      const feedback = form.querySelector('.reservation-feedback');
      const body = new FormData(form);
      submit.disabled = true;
      try {
        const csrf = await getCsrfTokenAsync();
        if (!csrf) throw new Error('No se pudo obtener el token de seguridad.');
        const response = await fetch(API_URL + '/pagos/' + encodeURIComponent(pago.id) + '/evidencia', {
          method: 'POST',
          credentials: 'include',
          headers: { 'X-XSRF-TOKEN': csrf },
          body: body
        });
        if (!response.ok) {
          feedback.textContent = await parseApiError(response, 'No se pudo enviar el comprobante.');
          return;
        }
        const actualizado = await response.json();
        form.remove();
        const estado = document.createElement('p');
        estado.textContent = 'Comprobante enviado. Estado: ' + actualizado.estado +
          '. El envío de la imagen no confirma el pago.';
        modal.querySelector('.yape-instructions').after(estado);
      } catch (error) {
        console.error('Error al enviar comprobante de Yape:', error);
        feedback.textContent = error.message || 'No se pudo conectar con el servidor.';
      } finally {
        submit.disabled = false;
      }
    });
  }
}

// ---------------------------------------------
// Login: usa el perfil que valida el backend para redirigir.
// ---------------------------------------------
const loginForm = document.getElementById('login-form');
const MENSAJE_LOGIN_FALLIDO =
  'No se pudo iniciar sesión. Verifica tu usuario y contraseña. Si necesitas ayuda para acceder, comunícate con el administrador de SportCourt.';
if (loginForm) {
  loginForm.addEventListener('submit', async function (e) {
    e.preventDefault();

    const identificador = document.getElementById('login-identificador').value.trim();
    const password = document.getElementById('password').value;

    try {
      const csrfRespuesta = await fetch(API_URL + '/csrf', {
        credentials: 'include'
      });
      if (!csrfRespuesta.ok) {
        throw new Error('No se pudo obtener el token CSRF: HTTP ' + csrfRespuesta.status);
      }

      const csrf = await csrfRespuesta.json();
      if (csrf.headerName !== 'X-XSRF-TOKEN' || !csrf.token) {
        throw new Error('La respuesta de /api/csrf no contiene un token válido');
      }

      const respuesta = await fetch(API_URL + '/login', {
        method: 'POST',
        credentials: 'include',
        headers: {
          'Content-Type': 'application/json',
          [csrf.headerName]: csrf.token
        },
        body: JSON.stringify({ usuario: identificador, password: password })
      });

      const usuario = await respuesta.json();

      if (!respuesta.ok) {
        alert(MENSAJE_LOGIN_FALLIDO);
        return;
      }

      localStorage.setItem('sportcourt_user', usuario.email);
      localStorage.setItem('sportcourt_user_id', usuario.id);
      const perfil = normalizarPerfilUI(usuario.rol);
      localStorage.setItem('sportcourt_role', perfil);
      localStorage.setItem('sportcourt_user_name', usuario.nombre);

      window.location.href = perfil === 'ADMIN' ? 'admin.html' : 'index.html';

    } catch (error) {
      console.error('Error al conectar con el backend:', error);
      alert('No se pudo conectar con el servidor.');
    }
  });
}

// Continuar como invitado (Login)
const guestLink = document.getElementById('guest-link');
if (guestLink) {
  guestLink.addEventListener('click', function (e) {
    e.preventDefault();
    localStorage.removeItem('sportcourt_user');
    localStorage.setItem('sportcourt_role', 'invitado');
    localStorage.setItem('sportcourt_user_name', 'Invitado');
    window.location.href = 'index.html';
  });
}

// ---------------------------------------------
// Registro con verificación de correo y recuperación de contraseña
// (login.html). Las validaciones de aquí solo mejoran la experiencia:
// las reglas reales (formato, duplicados, código, expiración, BCrypt)
// las aplica el backend.
// ---------------------------------------------
const authPanels = document.querySelectorAll('[data-auth-panel]');
if (authPanels.length) {
  // Datos del registro en curso: solo en memoria (nunca en localStorage),
  // para poder reenviar el código sin volver a pedirlos.
  let registroPendiente = null;
  let emailRecuperacion = '';

  const CODIGO_RE = /^\d{6}$/;

  function mostrarPanel(id) {
    authPanels.forEach(function (panel) { panel.hidden = panel.id !== id; });
    const panel = document.getElementById(id);
    panel.querySelectorAll('.auth-msg').forEach(function (msg) { msg.hidden = true; });
    const primerCampo = panel.querySelector('input');
    if (primerCampo) primerCampo.focus();
  }

  // textContent (no innerHTML): los mensajes del backend nunca se
  // interpretan como HTML.
  function mostrarMensaje(contenedor, texto, tipo) {
    const msg = contenedor.querySelector('.auth-msg');
    msg.textContent = texto;
    msg.className = 'auth-msg ' + tipo;
    msg.hidden = false;
  }

  function validarPasswords(password, confirmar) {
    if (password.length < 8) return 'La contraseña debe tener al menos 8 caracteres';
    if (password.length > 72) return 'La contraseña no puede superar 72 caracteres';
    if (password !== confirmar) return 'Las contraseñas no coinciden';
    return '';
  }

  async function postPublico(ruta, datos) {
    return fetch(API_URL + ruta, {
      method: 'POST',
      credentials: 'include',
      headers: {
        'Content-Type': 'application/json',
        'X-XSRF-TOKEN': await getCsrfTokenAsync()
      },
      body: JSON.stringify(datos)
    });
  }

  // Deshabilita el botón mientras la petición está en curso para evitar
  // envíos dobles; muestra un error genérico si no hay conexión.
  async function conBoton(boton, contenedor, accion) {
    boton.disabled = true;
    try {
      await accion();
    } catch (error) {
      console.error('Error al conectar con el backend:', error);
      mostrarMensaje(contenedor, 'No se pudo conectar con el servidor.', 'error');
    } finally {
      boton.disabled = false;
    }
  }

  function volverAlLogin(email, mensaje) {
    mostrarPanel('panel-login');
    document.getElementById('login-identificador').value = email;
    document.getElementById('password').value = '';
    document.getElementById('password').focus();
    mostrarMensaje(document.getElementById('login-form'), mensaje, 'ok');
  }

  // Navegación entre paneles
  document.getElementById('signup-link').addEventListener('click', function (e) {
    e.preventDefault();
    mostrarPanel('panel-registro');
  });
  document.getElementById('forgot-link').addEventListener('click', function (e) {
    e.preventDefault();
    const identificador = document.getElementById('login-identificador').value.trim();
    document.getElementById('olvido-email').value = identificador.includes('@') ? identificador : '';
    mostrarPanel('panel-olvido');
  });
  document.querySelectorAll('[data-auth-go]').forEach(function (link) {
    link.addEventListener('click', function (e) {
      e.preventDefault();
      mostrarPanel(link.dataset.authGo);
    });
  });

  // Registro paso 1: datos -> se envía el código al correo
  const registroForm = document.getElementById('registro-form');
  registroForm.addEventListener('submit', function (e) {
    e.preventDefault();
    const datos = {
      dni: document.getElementById('registro-dni').value.trim(),
      nombres: document.getElementById('registro-nombres').value.trim(),
      apellidos: document.getElementById('registro-apellidos').value.trim(),
      usuario: document.getElementById('registro-usuario').value.trim(),
      email: document.getElementById('registro-email').value.trim(),
      password: document.getElementById('registro-password').value,
      confirmarPassword: document.getElementById('registro-confirmar').value
    };

    const error = !/^\d{8}$/.test(datos.dni)
      ? 'El DNI debe tener ocho dígitos'
      : !datos.nombres
        ? 'Escribe tus nombres'
        : !datos.apellidos
          ? 'Escribe tus apellidos'
          : !datos.usuario
            ? 'El nombre de usuario es requerido'
      : validarEmailSegunRol(datos.email, 'usuario') || validarPasswords(datos.password, datos.confirmarPassword);
    if (error) {
      mostrarMensaje(registroForm, error, 'error');
      return;
    }

    conBoton(registroForm.querySelector('.submit-btn'), registroForm, async function () {
      const respuesta = await postPublico('/registro/solicitar-codigo', datos);
      if (!respuesta.ok) {
        mostrarMensaje(registroForm, await parseApiError(respuesta, 'No se pudo enviar el código.'), 'error');
        return;
      }
      registroPendiente = datos;
      document.getElementById('verificar-email-destino').textContent = datos.email;
      document.getElementById('verificar-codigo').value = '';
      mostrarPanel('panel-verificar');
      mostrarMensaje(verificarForm, 'Te enviamos un código. Revisa también la carpeta de spam.', 'ok');
    });
  });

  // Registro paso 2: código -> se crea la cuenta
  const verificarForm = document.getElementById('verificar-form');
  verificarForm.addEventListener('submit', function (e) {
    e.preventDefault();
    const codigo = document.getElementById('verificar-codigo').value.trim();
    if (!registroPendiente) {
      mostrarPanel('panel-registro');
      return;
    }
    if (!CODIGO_RE.test(codigo)) {
      mostrarMensaje(verificarForm, 'El código debe tener 6 dígitos', 'error');
      return;
    }

    conBoton(verificarForm.querySelector('.submit-btn'), verificarForm, async function () {
      const respuesta = await postPublico('/registro/verificar', { email: registroPendiente.email, codigo: codigo });
      if (!respuesta.ok) {
        mostrarMensaje(verificarForm, await parseApiError(respuesta, 'No se pudo verificar el código.'), 'error');
        return;
      }
      const email = registroPendiente.email;
      registroPendiente = null;
      registroForm.reset();
      volverAlLogin(email, '¡Cuenta creada y correo verificado! Ya puedes iniciar sesión.');
    });
  });

  document.getElementById('verificar-reenviar').addEventListener('click', function () {
    const boton = this;
    if (!registroPendiente) {
      mostrarPanel('panel-registro');
      return;
    }
    conBoton(boton, verificarForm, async function () {
      const respuesta = await postPublico('/registro/solicitar-codigo', registroPendiente);
      if (!respuesta.ok) {
        mostrarMensaje(verificarForm, await parseApiError(respuesta, 'No se pudo reenviar el código.'), 'error');
        return;
      }
      mostrarMensaje(verificarForm, 'Te enviamos un código nuevo. El anterior ya no es válido.', 'ok');
    });
  });

  // Recuperación paso 1: correo -> respuesta siempre genérica
  const olvidoForm = document.getElementById('olvido-form');

  async function solicitarCodigoRecuperacion(contenedor) {
    const respuesta = await postPublico('/password/solicitar-codigo', { email: emailRecuperacion });
    if (!respuesta.ok) {
      mostrarMensaje(contenedor, await parseApiError(respuesta, 'No se pudo procesar la solicitud.'), 'error');
      return false;
    }
    return true;
  }

  olvidoForm.addEventListener('submit', function (e) {
    e.preventDefault();
    const email = document.getElementById('olvido-email').value.trim();
    if (!email || !email.includes('@')) {
      mostrarMensaje(olvidoForm, 'Escribe un correo válido', 'error');
      return;
    }

    conBoton(olvidoForm.querySelector('.submit-btn'), olvidoForm, async function () {
      emailRecuperacion = email;
      if (!await solicitarCodigoRecuperacion(olvidoForm)) return;
      document.getElementById('restablecer-email-destino').textContent = email;
      restablecerForm.reset();
      mostrarPanel('panel-restablecer');
    });
  });

  // Recuperación paso 2 (una sola pantalla): código + nueva contraseña
  const restablecerForm = document.getElementById('restablecer-form');
  restablecerForm.addEventListener('submit', function (e) {
    e.preventDefault();
    const codigo = document.getElementById('restablecer-codigo').value.trim();
    const password = document.getElementById('restablecer-password').value;
    const confirmar = document.getElementById('restablecer-confirmar').value;

    const error = !CODIGO_RE.test(codigo)
      ? 'El código debe tener 6 dígitos'
      : validarPasswords(password, confirmar);
    if (error) {
      mostrarMensaje(restablecerForm, error, 'error');
      return;
    }

    conBoton(restablecerForm.querySelector('.submit-btn'), restablecerForm, async function () {
      const respuesta = await postPublico('/password/restablecer', {
        email: emailRecuperacion,
        codigo: codigo,
        password: password,
        confirmarPassword: confirmar
      });
      if (!respuesta.ok) {
        mostrarMensaje(restablecerForm, await parseApiError(respuesta, 'No se pudo cambiar la contraseña.'), 'error');
        return;
      }
      restablecerForm.reset();
      volverAlLogin(emailRecuperacion, 'Tu contraseña se actualizó. Ya puedes iniciar sesión.');
    });
  });

  document.getElementById('restablecer-reenviar').addEventListener('click', function () {
    const boton = this;
    conBoton(boton, restablecerForm, async function () {
      if (await solicitarCodigoRecuperacion(restablecerForm)) {
        mostrarMensaje(restablecerForm,
          'Si el correo está registrado, recibirás un código nuevo. El anterior ya no es válido.', 'ok');
      }
    });
  });
}

// ---------------------------------------------
// Navbar: se adapta según el rol activo
// ---------------------------------------------
const navbar = document.querySelector('.navbar');
if (navbar) {
  const role = getRole();
  const userChip = navbar.querySelector('.user-chip');
  const adminLink = navbar.querySelector('.admin-link');
  const reservasLink = navbar.querySelector('a[href="reservas.html"]');
  const perfilLink = navbar.querySelector('a[href="perfil.html"]');

  if (adminLink) adminLink.style.display = role === 'ADMIN' ? 'inline-block' : 'none';

  if (role === 'invitado') {
    if (userChip) {
      userChip.setAttribute('href', 'login.html');
      userChip.classList.add('guest-chip');
      userChip.innerHTML = 'Iniciar sesión';
    }
    // Mis Reservas y Perfil quedan bloqueados para invitados
    [reservasLink, perfilLink].forEach(function (link) {
      if (link) link.classList.add('locked-link');
    });
  } else {
    if (userChip) {
      const avatar = userChip.querySelector('.avatar');
      const nameSpan = userChip.querySelector('span:last-child');
      const name = getUserName();
      if (avatar) avatar.textContent = name.charAt(0).toUpperCase();
      if (nameSpan) {
        nameSpan.textContent = name;
        if (role === 'ADMIN') {
          nameSpan.innerHTML = escapeHtml(name) + '<span class="role-tag">Admin</span>';
        }
      }
    }
  }
}

// Enlaces bloqueados (Mis Reservas / Perfil para invitados) -> a login
document.querySelectorAll('.locked-link').forEach(function (link) {
  link.addEventListener('click', function (e) {
    e.preventDefault();
    window.location.href = 'login.html';
  });
});

// Páginas exclusivas de cuenta: si un invitado entra directo por URL, se le pide iniciar sesión
if (document.body.dataset.page === 'reservas' || document.body.dataset.page === 'perfil') {
  if (getRole() === 'invitado') window.location.href = 'login.html';
}

// Panel Admin: solo accesible para administradores
if (document.body.dataset.page === 'admin' && getRole() !== 'ADMIN') {
  window.location.href = 'index.html';
}

// Protección real del panel Admin mediante Spring Security
if (document.body.dataset.page === 'admin') {
  fetch(API_URL + '/usuarios', {
    method: 'GET',
    credentials: 'include'
  })
    .then(function (respuesta) {
      if (respuesta.status === 403 || respuesta.status === 401) {
        window.location.href = 'index.html';
        return null;
      }

      if (!respuesta.ok) {
        throw new Error('No se pudo verificar el acceso de administrador');
      }

      return respuesta.json();
    })
    .catch(function (error) {
      console.error('Error verificando permisos de administrador:', error);
      window.location.href = 'index.html';
    });
}

// ---------------------------------------------
// Botones "Ver canchas" (Inicio) -> van a Canchas
// ---------------------------------------------
document.querySelectorAll('.cta-btn, .offer-btn').forEach(function (btn) {
  btn.addEventListener('click', function () {
    window.location.href = 'canchas.html';
  });
});

// ---------------------------------------------
// Canchas: filtro por deporte + búsqueda por nombre
// ---------------------------------------------
let canchasAPI = null;

const courtsGrid = document.getElementById('courts-grid');
if (courtsGrid) {
  const filterPillsContainer = document.querySelector('.filter-pills');
  const searchInput = document.getElementById('court-search');
  const resultsCount = document.getElementById('results-count');
  let activeFilter = 'todos';
  let deportesCatalogo = [];

  function attachCourtImageFallbacks() {
    courtsGrid.querySelectorAll('.court-image').forEach(function (image) {
      function useFallback() {
        if (image.dataset.fallbackApplied === 'true') return;
        image.dataset.fallbackApplied = 'true';
        const sport = image.closest('.court-card')?.dataset.sport || '';
        image.src = window.SportCourtCourtPresentation.presentacion(sport).fallback;
      }

      image.addEventListener('error', useFallback, { once: true });
      if (image.complete && image.naturalWidth === 0) useFallback();
    });
  }

  function renderSportFilters(deportes) {
    const allSports = deportes.concat((canchasAPI || []).map(function (cancha) {
      return cancha.sport;
    }).filter(Boolean));
    const uniqueSports = Array.from(new Map(allSports.map(function (deporte) {
      return [claveCatalogo(deporte), deporte];
    })).values());
    filterPillsContainer.innerHTML = '<button class="filter-pill' +
      (activeFilter === 'todos' ? ' active' : '') + '" data-filter="todos">Todos</button>' +
      uniqueSports.map(function (deporte) {
        const activeClass = claveCatalogo(activeFilter) === claveCatalogo(deporte) ? ' active' : '';
        return '<button class="filter-pill' + activeClass + '" data-filter="' + escapeHtml(deporte) + '">' +
          escapeHtml(etiquetaDeporte(deporte)) + '</button>';
      }).join('');
    filterPillsContainer.querySelectorAll('.filter-pill').forEach(function (pill) {
      pill.addEventListener('click', function () {
        filterPillsContainer.querySelectorAll('.filter-pill').forEach(function (p) {
          p.classList.remove('active');
        });
        pill.classList.add('active');
        activeFilter = pill.dataset.filter;
        applyFilters();
      });
    });
  }

  function renderPublicCourts() {
    const courts = canchasAPI || getCourts();
    courtsGrid.innerHTML = courts.map(function (c) {
      const available = c.status === 'disponible';
      const presentation = window.SportCourtCourtPresentation.presentacion(c.sport);
      const imageSource = presentation.image || c.image || presentation.fallback;
      return '<article class=\"court-card\" data-court-id=\"' + c.id + '\" data-sport=\"' + escapeHtml(c.sport) + '\" data-name=\"' + escapeHtml(c.name) + '\">' +
        '<div class=\"court-media' + (available ? '' : ' is-unavailable') + '\">' +
        '<img class=\"court-image\" src=\"' + escapeHtml(imageSource) + '\" alt=\"' + escapeHtml(c.name + ' - ' + presentation.label) + '\" loading=\"lazy\">' +
        '<span class=\"court-tag\">' + escapeHtml(etiquetaDeporte(c.sport)) + '</span>' +
        '<span class=\"court-status ' + (available ? 'available' : 'unavailable') + '\">' + (available ? 'Disponible' : 'No disponible') + '</span>' +
        '</div>' +
        '<div class=\"court-body\">' +
        '<h3>' + escapeHtml(c.name) + '</h3>' +
        '<p>' + escapeHtml(c.desc || 'Cancha deportiva disponible para reservas.') + '</p>' +
        '<div class=\"court-footer\"><div class=\"court-price\">S/ ' + Number(c.price || 0) + ' <span>/ hora</span></div>' +
        '<div class=\"court-capacity\">👥 ' + (Number(c.capacity) > 0 ? 'hasta ' + Number(c.capacity) : 'Capacidad no indicada') + '</div></div>' +
        (available ? '<button class=\"reserve-btn\" type=\"button\">Reservar cancha</button>' : '<button class=\"reserve-btn\" type=\"button\" disabled>No disponible</button>') +
        '</div></article>';
    }).join('');

    attachCourtImageFallbacks();

    courtsGrid.querySelectorAll('.reserve-btn').forEach(function (btn) {
      btn.addEventListener('click', function () {
        const card = btn.closest('.court-card');
        if (card) openReservation(card.dataset.courtId);
      });
    });
  }

  attachCourtImageFallbacks();

  cargarCanchasDesdeAPI().then(function (canchas) {

    if (Array.isArray(canchas) && canchas.length > 0) {

      canchasAPI = canchas.map(function (c) {
        return {
          id: String(c.id),
          sport: c.sport,
          name: c.name,
          desc: c.description || '',
          price: Number(c.price),
          capacity: Number(c.capacity),
          image: c.image || '',
          status: c.status
        };
      });

      renderPublicCourts();
      renderSportFilters(deportesCatalogo);
      applyFilters();

    } else {
      renderPublicCourts();
    }

    resaltarCanchaSolicitada();
  });

  cargarCatalogoDesdeAPI('deportes').then(function (deportes) {
    deportesCatalogo = deportes;
    renderSportFilters(deportesCatalogo);
    applyFilters();
  }).catch(function (error) {
    console.error('Error al cargar los deportes para los filtros:', error);
    renderSportFilters([]);
    applyFilters();
  });

  // Si se llega desde "Ver cancha" (canchas.html?cancha=ID), desplaza la
  // vista hasta esa cancha y la resalta.
  function resaltarCanchaSolicitada() {
    const id = new URLSearchParams(window.location.search).get('cancha');
    if (!id) return;
    const card = Array.from(courtsGrid.querySelectorAll('.court-card')).find(function (c) {
      return c.dataset.courtId === id;
    });
    if (!card) return;
    card.style.outline = '3px solid #16a34a';
    card.style.outlineOffset = '4px';
    card.scrollIntoView({ behavior: 'smooth', block: 'center' });
  }

  function applyFilters() {
    const query = (searchInput ? searchInput.value : '').trim().toLowerCase();
    const cards = document.querySelectorAll('.court-card');
    let visible = 0;

    cards.forEach(function (card) {
      const matchesSport = activeFilter === 'todos'
        || claveCatalogo(card.dataset.sport) === claveCatalogo(activeFilter);
      const matchesQuery = card.dataset.name.toLowerCase().includes(query);
      const show = matchesSport && matchesQuery;
      card.hidden = !show;
      if (show) visible++;
    });

    if (resultsCount) resultsCount.textContent = visible;
  }

  if (searchInput) {
    searchInput.addEventListener('input', applyFilters);
  }
}

// ---------------------------------------------
// Clases: renderizado dinámico desde la API (clases.html)
// ---------------------------------------------
let clasesPublicAPI = null;

const classesGrid = document.getElementById('classes-grid');
if (classesGrid) {

  function renderPublicClasses() {
    const clases = clasesPublicAPI;
    if (!Array.isArray(clases) || clases.length === 0) return;

    classesGrid.innerHTML = clases.map(function (k) {
      return '<article class=\"class-card\">' +
        '<div class=\"class-top\">' +
        '<div class=\"class-icon\">' + k.icon + '</div>' +
        '<span class=\"class-slots ' + (k.slots <= 3 ? 'low' : 'ok') + '\">' + k.slots + ' cupos</span>' +
        '</div>' +
        '<h3>' + escapeHtml(k.name) + '</h3>' +
        '<p class=\"class-level\">' + escapeHtml(k.level) + '</p>' +
        '<div class=\"class-meta\">' +
        '<div class=\"class-meta-row\"><span class=\"meta-icon\">🕒</span> ' + escapeHtml(k.schedule) + '</div>' +
        '<div class=\"class-meta-row\"><span class=\"meta-icon\">👨‍🏫</span> Prof. ' + escapeHtml(k.professor) + '</div>' +
        '</div>' +
        '<div class=\"class-footer\">' +
        '<div class=\"class-price\">S/ ' + k.price + ' <span>/mes</span></div>' +
        '<button class=\"enroll-btn\" data-id=\"' + k.id + '\">Inscribirse</button>' +
        '</div>' +
        '</article>';
    }).join('');

    wireEnrollButtons();
    cargarEstadoInscripciones();
  }

  cargarClasesDesdeAPI().then(function (clases) {
    if (Array.isArray(clases) && clases.length > 0) {
      clasesPublicAPI = clases.map(mapClaseDesdeAPI);
      renderPublicClasses();
    }
  });
}

// ---------------------------------------------
// Reservas: calendario + horarios + persistencia local
// ---------------------------------------------
const reservationModal = document.getElementById('reservation-modal');
const reservationForm = document.getElementById('reservation-form');
const reservationDate = document.getElementById('reservation-date');
const reservationTime = document.getElementById('reservation-time');
const timeSlots = document.getElementById('time-slots');
const reservationFeedback = document.getElementById('reservation-feedback');
const reservationCourtName = document.getElementById('reservation-court-name');
const reservationPrice = document.getElementById('reservation-price');
const reservationClose = document.getElementById('reservation-close');

function getCourts() {
  return Array.isArray(canchasAPI) ? canchasAPI : [];
}
// =============================================
// API BACKEND - CANCHAS
// =============================================
async function cargarClasesDesdeAPI() {
  try {
    const respuesta = await fetch(API_URL + '/clases', {
      credentials: 'include'
    });

    if (!respuesta.ok) {
      throw new Error('Error HTTP clases: ' + respuesta.status);
    }

    const clases = await respuesta.json();

    return asArray(clases, 'GET /clases');

  } catch (error) {
    console.error('Error al conectar clases con el backend:', error);
    return [];
  }
}

let clasesDesdeAPI = [];

cargarClasesDesdeAPI().then(function (clases) {
  clasesDesdeAPI = clases.map(mapClaseDesdeAPI);

  classes = clasesDesdeAPI;

  if (typeof renderClasses === 'function') {
    renderClasses();
  }
});

function getCourt(courtId) {
  return getCourts().find(function (c) { return c.id === courtId; }) || null;
}
const HOURS = ['06:00', '07:00', '08:00', '09:00', '10:00', '11:00', '12:00', '13:00', '14:00', '15:00', '16:00', '17:00', '18:00', '19:00', '20:00', '21:00'];

function localDateKey(date) {
  const y = date.getFullYear();
  const m = String(date.getMonth() + 1).padStart(2, '0');
  const d = String(date.getDate()).padStart(2, '0');
  return y + '-' + m + '-' + d;
}
function displayDate(dateKey) {
  const parts = dateKey.split('-');
  const d = new Date(Number(parts[0]), Number(parts[1]) - 1, Number(parts[2]));
  return d.toLocaleDateString('es-PE', { day: '2-digit', month: 'long', year: 'numeric' });
}
let reservasAPI = [];

function getReservations() {
  return reservasAPI;
}
async function cargarReservasDesdeAPI() {
  try {
    // Obtener reservas desde el backend
    const respuestaReservas = await fetch(API_URL + '/reservas', {
      credentials: 'include'
    });
    if (!respuestaReservas.ok) {
      throw new Error('Error HTTP reservas: ' + respuestaReservas.status);
    }
    const reservas = asArray(await respuestaReservas.json(), 'GET /reservas');
    // Obtener canchas desde el backend
    const respuestaCanchas = await fetch(API_URL + '/canchas', {
      credentials: 'include'
    });
    if (!respuestaCanchas.ok) {
      throw new Error('Error HTTP canchas: ' + respuestaCanchas.status);
    }
    const canchas = asArray(await respuestaCanchas.json(), 'GET /canchas');
    // Adaptar las reservas al formato que usa el frontend
    reservasAPI = reservas.map(function (r) {
      const cancha = canchas.find(function (c) {
        return String(c.id) === String(r.canchaId);
      });
      return {
        id: String(r.id),
        usuarioId: String(r.usuarioId),
        user: '',
        userName: '',
        courtId: String(r.canchaId),
        item: cancha ? cancha.name : 'Cancha',
        dateKey: r.fecha,
        date: r.fecha,
        time: String(r.horaInicio).slice(0, 5) +
          ' — ' +
          String(r.horaFin).slice(0, 5),
        price: cancha ? Number(cancha.price) : 0,
        status: r.estado,
        createdAt: ''
      };
    });
    return reservasAPI;
  } catch (error) {
    console.error('Error al conectar reservas con el backend:', error);
    return [];
  }
}

function reservationDateKey(r) {
  if (r.dateKey) return r.dateKey;
  const match = String(r.date || '').match(/(\d{1,2})\s+([A-Za-zÁÉÍÓÚáéíóú]+)\s+(\d{4})/i);
  if (!match) return '';
  const months = { enero: 1, febrero: 2, marzo: 3, abril: 4, mayo: 5, junio: 6, julio: 7, agosto: 8, septiembre: 9, octubre: 10, noviembre: 11, diciembre: 12 };
  const month = months[match[2].toLowerCase()];
  return month ? match[3] + '-' + String(month).padStart(2, '0') + '-' + String(match[1]).padStart(2, '0') : '';
}
function reservationHour(r) { return String(r.time || '').split(' ')[0].split('—')[0].trim(); }
function isOccupied(courtId, dateKey, hour) {
  return getReservations().some(function (r) {
    const court = getCourt(courtId);
    const sameCourt = (r.courtId === courtId) || (!r.courtId && court && r.item === court.name);
    const active = r.status !== 'cancelada';
    return sameCourt && active && reservationDateKey(r) === dateKey && reservationHour(r) === hour;
  });
}
function renderTimeSlots() {
  if (!timeSlots || !reservationDate || !reservationTime) return;
  const dateKey = reservationDate.value;
  const courtId = reservationForm.dataset.courtId;
  reservationTime.value = '';
  timeSlots.innerHTML = '';
  if (!dateKey || !courtId) return;
  HOURS.forEach(function (hour) {
    const btn = document.createElement('button');
    btn.type = 'button';
    btn.className = 'time-slot' + (isOccupied(courtId, dateKey, hour) ? ' occupied' : '');
    btn.textContent = hour + ' — ' + String(Number(hour.slice(0, 2)) + 1).padStart(2, '0') + ':00';
    btn.dataset.time = hour;
    btn.disabled = isOccupied(courtId, dateKey, hour);
    btn.addEventListener('click', function () {
      timeSlots.querySelectorAll('.time-slot').forEach(function (b) { b.classList.remove('selected'); });
      btn.classList.add('selected');
      reservationTime.value = hour;
      reservationFeedback.textContent = '';
    });
    timeSlots.appendChild(btn);
  });
}
function openReservation(courtId) {
  if (getRole() === 'invitado') { window.location.href = 'login.html'; return; }
  const court = getCourt(courtId);
  if (!court || court.status !== 'disponible') { alert('Esta cancha no está disponible.'); return; }
  reservationForm.dataset.courtId = courtId;
  reservationCourtName.textContent = court.name;
  reservationPrice.textContent = 'S/ ' + court.price;
  reservationFeedback.textContent = '';
  const today = new Date();
  reservationDate.min = localDateKey(today);
  if (!reservationDate.value || reservationDate.value < reservationDate.min) reservationDate.value = reservationDate.min;
  renderTimeSlots();
  reservationModal.classList.add('open');
  reservationModal.setAttribute('aria-hidden', 'false');
}
function closeReservation() {
  if (!reservationModal) return;
  reservationModal.classList.remove('open');
  reservationModal.setAttribute('aria-hidden', 'true');
}

if (reservationDate) reservationDate.addEventListener('change', renderTimeSlots);
if (reservationClose) reservationClose.addEventListener('click', closeReservation);
if (reservationModal) reservationModal.addEventListener('click', function (e) { if (e.target === reservationModal) closeReservation(); });
document.addEventListener('keydown', function (e) { if (e.key === 'Escape') closeReservation(); });
if (reservationForm) {
  reservationForm.addEventListener('submit', async function (e) {
    e.preventDefault();
    const courtId = reservationForm.dataset.courtId;
    const court = getCourt(courtId);
    const dateKey = reservationDate.value;
    const hour = reservationTime.value;
    if (!court || !dateKey || !hour) { reservationFeedback.textContent = 'Selecciona una fecha y un horario.'; return; }
    if (dateKey < reservationDate.min) { reservationFeedback.textContent = 'La fecha no puede ser anterior a hoy.'; return; }
    if (isOccupied(courtId, dateKey, hour)) { reservationFeedback.textContent = 'Ese horario acaba de ser ocupado. Elige otro.'; renderTimeSlots(); return; }

    try {
      const respuesta = await fetch(API_URL + '/reservas', {
        method: 'POST',
        credentials: 'include',
        headers: {
          'Content-Type': 'application/json',
          'X-XSRF-TOKEN': await getCsrfTokenAsync()
        },
        body: JSON.stringify({
          usuarioId: Number(localStorage.getItem('sportcourt_user_id')),
          canchaId: Number(courtId),
          fecha: dateKey,
          horaInicio: hour + ':00',
          horaFin: String(Number(hour.split(':')[0]) + 1).padStart(2, '0') + ':00',
          estado: 'confirmada'
        })
      });

      if (!respuesta.ok) {
        reservationFeedback.textContent = await parseApiError(respuesta, 'No se pudo guardar la reserva.');
        renderTimeSlots();
        return;
      }

      const reservaCreada = await respuesta.json();
      closeReservation();
      try {
        await cargarReservasDesdeAPI();
        const pagoResponse = await fetch(API_URL + '/pagos/reserva/' + encodeURIComponent(reservaCreada.id), {
          credentials: 'include'
        });
        if (!pagoResponse.ok) throw new Error('No se pudo cargar el pago.');
        const pago = await pagoResponse.json();
        await abrirDialogoPagoYape(pago.id);
      } catch (paymentError) {
        console.error('Reserva guardada; no se pudo abrir el flujo de pago:', paymentError);
        alert('La reserva se registró. No se pudo abrir el pago ahora; consulta Mis Reservas para continuar.');
        window.location.href = 'reservas.html';
      }

    } catch (error) {
      console.error('Error al guardar la reserva en el backend:', error);
      reservationFeedback.textContent = 'No se pudo conectar con el servidor.';
    }
  });
}

// ---------------------------------------------
// Mis Reservas: renderiza las reservas reales del usuario
// ---------------------------------------------
const reservasList = document.getElementById('reservas-list');
if (reservasList) {
  let pagosUsuario = [];
  async function cargarPagosUsuario() {
    const response = await fetch(API_URL + '/pagos', { credentials: 'include' });
    if (!response.ok) throw new Error('No se pudieron cargar los pagos.');
    pagosUsuario = asArray(await response.json(), 'GET /pagos');
  }
  const editReservationModal = document.createElement('div');
  editReservationModal.className = 'reservation-modal';
  editReservationModal.setAttribute('aria-hidden', 'true');
  editReservationModal.innerHTML =
    '<section class="reservation-modal-card" role="dialog" aria-modal="true" aria-labelledby="edit-reservation-title">' +
    '<button class="modal-close edit-reservation-close" type="button" aria-label="Cerrar">&times;</button>' +
    '<div class="reservation-modal-header"><span class="modal-icon">📅</span><div><h2 id="edit-reservation-title">Modificar reserva</h2><p>Actualiza la fecha y el horario.</p></div></div>' +
    '<form id="edit-reservation-form">' +
    '<div class="reservation-field"><label for="edit-reservation-date">Fecha</label><input id="edit-reservation-date" type="date" required></div>' +
    '<div class="reservation-field"><label for="edit-reservation-time">Horario</label><select id="edit-reservation-time" required></select></div>' +
    '<p class="reservation-feedback" id="edit-reservation-feedback" role="alert"></p>' +
    '<button class="confirm-reservation-btn" type="submit">Guardar cambios</button>' +
    '</form></section>';
  document.body.appendChild(editReservationModal);

  const editReservationForm = editReservationModal.querySelector('#edit-reservation-form');
  const editReservationDate = editReservationModal.querySelector('#edit-reservation-date');
  const editReservationTime = editReservationModal.querySelector('#edit-reservation-time');
  const editReservationFeedback = editReservationModal.querySelector('#edit-reservation-feedback');
  const editReservationSubmit = editReservationForm.querySelector('[type="submit"]');
  let editingReservationId = null;

  HOURS.forEach(function (hour) {
    const option = document.createElement('option');
    option.value = hour;
    option.textContent = hour + ' — ' + String(Number(hour.slice(0, 2)) + 1).padStart(2, '0') + ':00';
    editReservationTime.appendChild(option);
  });

  function closeEditReservation() {
    editReservationModal.classList.remove('open');
    editReservationModal.setAttribute('aria-hidden', 'true');
    editingReservationId = null;
  }

  function openEditReservation(id) {
    const reserva = getReservations().find(function (r) {
      return String(r.id) === String(id);
    });
    if (!reserva || (reserva.status !== 'confirmada' && reserva.status !== 'pendiente')) return;

    editingReservationId = String(reserva.id);
    editReservationDate.min = localDateKey(new Date());
    editReservationDate.value = reserva.dateKey || reservationDateKey(reserva);
    editReservationTime.value = reservationHour(reserva);
    if (editReservationTime.value !== reservationHour(reserva)) {
      const horaInicio = reservationHour(reserva);
      const option = document.createElement('option');
      option.value = horaInicio;
      option.textContent = reserva.time;
      editReservationTime.appendChild(option);
      editReservationTime.value = horaInicio;
    }
    editReservationFeedback.textContent = '';
    editReservationModal.classList.add('open');
    editReservationModal.setAttribute('aria-hidden', 'false');
    editReservationDate.focus();
  }

  editReservationModal.querySelectorAll('.edit-reservation-close').forEach(function (button) {
    button.addEventListener('click', closeEditReservation);
  });
  editReservationModal.addEventListener('click', function (event) {
    if (event.target === editReservationModal) closeEditReservation();
  });

  editReservationForm.addEventListener('submit', async function (event) {
    event.preventDefault();
    const reserva = getReservations().find(function (r) {
      return String(r.id) === editingReservationId;
    });
    if (!reserva) {
      editReservationFeedback.textContent = 'No se encontró la reserva que deseas modificar.';
      return;
    }

    const horaInicio = editReservationTime.value;
    const horaFin = String(Number(horaInicio.slice(0, 2)) + 1).padStart(2, '0') + ':00';
    editReservationFeedback.textContent = '';
    editReservationSubmit.disabled = true;

    try {
      const response = await fetch(API_URL + '/reservas/' + encodeURIComponent(reserva.id), {
        method: 'PUT',
        credentials: 'include',
        headers: {
          'Content-Type': 'application/json',
          'X-XSRF-TOKEN': await getCsrfTokenAsync()
        },
        body: JSON.stringify({
          id: Number(reserva.id),
          usuarioId: Number(reserva.usuarioId),
          canchaId: Number(reserva.courtId),
          fecha: editReservationDate.value,
          horaInicio: horaInicio + ':00',
          horaFin: horaFin + ':00',
          estado: reserva.status
        })
      });

      if (!response.ok) {
        editReservationFeedback.textContent = await parseApiError(response, 'No se pudo modificar la reserva.');
        return;
      }

      await response.json();
      const reservasActualizadas = await cargarReservasDesdeAPI();
      const reservaActualizada = reservasActualizadas.find(function (r) {
        return String(r.id) === String(reserva.id);
      });
      if (!reservaActualizada) {
        editReservationFeedback.textContent = 'La reserva se modificó, pero no se pudo recargar. Vuelve a cargar la página.';
        return;
      }

      renderUserReservations(currentFilter);
      closeEditReservation();
      alert('Reserva modificada correctamente.');
    } catch (error) {
      console.error('Error al modificar la reserva:', error);
      editReservationFeedback.textContent = 'No se pudo conectar con el servidor.';
    } finally {
      editReservationSubmit.disabled = false;
    }
  });

  function renderUserReservations(filter) {
    const currentUserId = localStorage.getItem('sportcourt_user_id');

    const all = getReservations().filter(function (r) {
      return String(r.usuarioId) === String(currentUserId);
    });
    const filtered = filter === 'todas' ? all : all.filter(function (r) { return r.status === filter; });
    reservasList.innerHTML = filtered.length ? filtered.map(function (r) {
      const payment = pagosUsuario.find(function (p) { return Number(p.reservaId) === Number(r.id); });
      const statusLabels = { confirmada: 'Confirmada', pendiente: 'Pendiente', cancelada: 'Cancelada', completada: 'Completada' };
      const statusLabel = statusLabels[r.status] || r.status;
      const isActive = r.status === 'confirmada' || r.status === 'pendiente';
      const canCancel = r.status !== 'cancelada';
      return '<article class="reserva-card" data-status="' + r.status + '">' +
        '<div class="reserva-info">' +
        '<div class="reserva-tags"><span class="reserva-sport-tag">🏟️ Cancha</span><span class="reserva-status ' + r.status + '">' + statusLabel + '</span></div>' +
        '<h3>' + escapeHtml(r.item) + '</h3>' +
        '<div class="reserva-meta"><span>📅 ' + escapeHtml(r.date) + '</span><span>🕒 ' + escapeHtml(r.time) + '</span></div>' +
        '<p>Pago: ' + escapeHtml(payment ? payment.estado : 'No disponible para operaciones antiguas') + '</p>' +
        '<div class="reserva-actions">' +
        '<button class="ver-btn" data-court-id="' + escapeHtml(r.courtId) + '" type="button">Ver cancha</button>' +
        (isActive ? '<button class="modify-btn" data-id="' + escapeHtml(r.id) + '" type="button">Modificar</button>' : '') +
        (canCancel ? '<button class="cancel-btn" data-id="' + r.id + '" type="button">Cancelar</button>' : '') +
        (payment ? '<a class="button-secondary" href="comprobante.html?id=' + encodeURIComponent(payment.id) + '">Ver comprobante imprimible</a>' : '') +
        (payment && (payment.estado === 'PENDIENTE' || payment.estado === 'RECHAZADO') && canCancel
          ? '<button class="registrar-pago-btn" data-id="' + payment.id + '" type="button">' +
            (payment.estado === 'RECHAZADO' ? 'Reenviar comprobante Yape' : 'Completar pago Yape') + '</button>' : '') +
        '</div></div><div class="reserva-price"><div class="amount">S/ ' +
        (payment ? Number(payment.importe).toFixed(2) : Number(r.price).toFixed(2)) +
        '</div><div class="duration">Importe total</div></div></article>';
    }).join('') : '<div class="empty-state"><h3>No tienes reservas en este filtro.</h3><p>Ve a Canchas para seleccionar un día y horario disponible.</p></div>';
    const active = all.filter(function (r) { return r.status === 'confirmada' || r.status === 'pendiente'; }).length;
    const spent = pagosUsuario.filter(function (p) { return p.tipoOperacion === 'RESERVA' && p.estado === 'PAGADO'; })
      .reduce(function (sum, p) { return sum + Number(p.importe || 0); }, 0);
    const ac = document.getElementById('activas-count'); if (ac) ac.textContent = active;
    const tg = document.getElementById('total-gastado'); if (tg) tg.textContent = 'S/ ' + spent;
  }
  let currentFilter = 'todas';
  const tabs = document.querySelectorAll('.reservas-tab');
  tabs.forEach(function (tab) { tab.addEventListener('click', function () { tabs.forEach(function (t) { t.classList.remove('active'); }); tab.classList.add('active'); currentFilter = tab.dataset.tab; renderUserReservations(currentFilter); }); });
  reservasList.addEventListener('click', async function (e) {
    const ver = e.target.closest('.ver-btn');
    if (ver) {
      // Lleva al catálogo de canchas y resalta la cancha de esta reserva
      window.location.href = 'canchas.html?cancha=' + encodeURIComponent(ver.dataset.courtId || '');
      return;
    }
    const modify = e.target.closest('.modify-btn');
    if (modify) {
      openEditReservation(modify.dataset.id);
      return;
    }
    const cancel = e.target.closest('.cancel-btn');
    if (cancel) {
      const id = cancel.dataset.id;
      try {
        const response = await fetch(API_URL + '/reservas/' + id + '/cancelar', {
          method: 'PUT',
          credentials: 'include',
          headers: {
            'X-XSRF-TOKEN': await getCsrfTokenAsync()
          }
        });

        if (!response.ok) {
          alert(await parseApiError(response, 'No se pudo cancelar la reserva.'));
          return;
        }

        await response.json();
        reservasAPI = reservasAPI.map(function (r) {
          return String(r.id) === String(id)
            ? Object.assign({}, r, { status: 'cancelada' })
            : r;
        });
        renderUserReservations(currentFilter);
      } catch (error) {
        console.error('Error al cancelar la reserva:', error);
        alert('No se pudo conectar con el servidor.');
      }
      return;
    }
    const registrarPago = e.target.closest('.registrar-pago-btn');
    if (registrarPago) {
      try { await abrirDialogoPagoYape(registrarPago.dataset.id); }
      catch (error) { alert(error.message || 'No se pudo abrir el pago.'); }
    }
  });
  cargarReservasDesdeAPI()
    .then(cargarPagosUsuario)
    .then(function () {
      renderUserReservations(currentFilter);
    })
    .catch(function (error) {
      console.error('Error al cargar datos de reservas:', error);
      cargarPagosUsuario().catch(function (paymentError) {
        console.error('Error al cargar los comprobantes de pago:', paymentError);
      }).finally(function () { renderUserReservations(currentFilter); });
    });
}
// ---------------------------------------------
// Clases: inscripción y recuperación del estado
// ---------------------------------------------

async function cargarEstadoInscripciones() {
  const currentUserId = Number(localStorage.getItem('sportcourt_user_id'));

  if (getRole() === 'ADMIN') {
    document.querySelectorAll('.enroll-btn').forEach(function (btn) {
      btn.textContent = 'No disponible para admin';
      btn.disabled = true;
    });
    return;
  }

  if (!currentUserId || getRole() === 'invitado') {
    return;
  }

  try {
    const respuesta = await fetch(API_URL + '/inscripciones', {
      credentials: 'include'
    });

    if (!respuesta.ok) {
      throw new Error('Error HTTP inscripciones: ' + respuesta.status);
    }

    const inscripciones = asArray(await respuesta.json(), 'GET /inscripciones');

    const misInscripciones = inscripciones.filter(function (i) {
      return Number(i.usuarioId) === currentUserId &&
        i.estado === 'inscrita';
    });

    document.querySelectorAll('.enroll-btn').forEach(function (btn) {
      const claseId = Number(btn.dataset.id);

      const yaInscrito = misInscripciones.some(function (i) {
        return Number(i.claseId) === claseId;
      });

      if (yaInscrito) {
        btn.textContent = 'Inscrito ✓';
        btn.classList.add('enrolled');
        btn.disabled = true;
      }
    });

  } catch (error) {
    console.error('Error al cargar las inscripciones:', error);
  }
}

function wireEnrollButtons() {
  document.querySelectorAll('.enroll-btn').forEach(function (btn) {
    btn.addEventListener('click', async function () {

      if (getRole() === 'invitado') {
        window.location.href = 'login.html';
        return;
      }

      if (getRole() === 'ADMIN') {
        alert('Los administradores no pueden inscribirse a clases.');
        return;
      }

      const claseId = Number(btn.dataset.id);
      const localNow = new Date(Date.now() - new Date().getTimezoneOffset() * 60000);

      const inscripcion = {
        usuarioId: Number(localStorage.getItem('sportcourt_user_id')),
        claseId: claseId,
        fecha: localNow.toISOString().split('T')[0],
        estado: 'inscrita'
      };

      try {
        const respuesta = await fetch(API_URL + '/inscripciones', {
          method: 'POST',
          credentials: 'include',
          headers: {
            'Content-Type': 'application/json',
            'X-XSRF-TOKEN': await getCsrfTokenAsync()
          },
          body: JSON.stringify(inscripcion)
        });

        if (!respuesta.ok) {
          alert(await parseApiError(respuesta, 'No se pudo guardar la inscripción.'));
          return;
        }

        const inscripcionCreada = await respuesta.json();

        btn.textContent = 'Inscrito ✓';
        btn.classList.add('enrolled');
        btn.disabled = true;

        try {
          const pagoResponse = await fetch(API_URL + '/pagos/inscripcion/' + encodeURIComponent(inscripcionCreada.id), {
            credentials: 'include'
          });
          if (!pagoResponse.ok) throw new Error('No se pudo cargar el pago.');
          const pago = await pagoResponse.json();
          await abrirDialogoPagoYape(pago.id);
        } catch (paymentError) {
          console.error('Inscripción guardada; no se pudo abrir el flujo de pago:', paymentError);
          alert('La inscripción se registró. No se pudo abrir el pago ahora; consulta Mis Reservas para continuar.');
          window.location.href = 'reservas.html';
        }

      } catch (error) {
        console.error('Error al guardar la inscripción:', error);
        alert('No se pudo guardar la inscripción.');
      }
    });
  });
}

// Recuperar el estado guardado en MySQL al cargar la página
if (document.querySelectorAll('.enroll-btn').length > 0) {
  wireEnrollButtons();
  cargarEstadoInscripciones();
}
if (document.getElementById('inscripciones-list')) {
  cargarMisInscripciones();
}
// ---------------------------------------------
// Mis Inscripciones: muestra las inscripciones del usuario
// ---------------------------------------------
async function abrirModalCambioClase(inscripcion) {
  const clases = await cargarClasesDesdeAPI();
  const clasesDisponibles = clases.filter(function (clase) {
    return Number(clase.id) !== Number(inscripcion.claseId) && Number(clase.slots) > 0;
  });

  if (clasesDisponibles.length === 0) {
    alert('No hay otras clases disponibles para cambiar esta inscripción.');
    return;
  }

  const modal = document.createElement('div');
  modal.className = 'reservation-modal open';
  modal.setAttribute('aria-hidden', 'false');
  modal.innerHTML =
    '<section class="reservation-modal-card" role="dialog" aria-modal="true" aria-labelledby="change-enrollment-title">' +
    '<button class="modal-close" type="button" aria-label="Cerrar">&times;</button>' +
    '<div class="reservation-modal-header"><span class="modal-icon">📚</span><div><h2 id="change-enrollment-title">Modificar inscripción</h2><p>Selecciona otra clase.</p></div></div>' +
    '<form class="change-enrollment-form">' +
    '<div class="reservation-field"><label for="change-enrollment-class">Clase</label><select id="change-enrollment-class" required class="w-full rounded-lg border border-gray-300 p-3"></select></div>' +
    '<div class="mb-4 rounded-lg bg-gray-50 p-3 text-sm text-gray-600" aria-live="polite"></div>' +
    '<p class="reservation-feedback" role="alert"></p>' +
    '<p class="mb-3 text-sm text-gray-500">El sistema verificará los cupos disponibles al guardar.</p>' +
    '<button class="confirm-reservation-btn" type="submit">Guardar cambios</button>' +
    '</form></section>';

  const select = modal.querySelector('#change-enrollment-class');
  const details = modal.querySelector('[aria-live="polite"]');
  const feedback = modal.querySelector('.reservation-feedback');
  const form = modal.querySelector('.change-enrollment-form');
  const submit = form.querySelector('[type="submit"]');
  let closing = false;

  function closeModal() {
    if (closing) return;
    closing = true;
    modal.remove();
  }

  function mostrarDetallesClase() {
    const clase = clasesDisponibles.find(function (item) {
      return String(item.id) === select.value;
    });
    details.textContent = clase
      ? [clase.name, clase.level, 'Horario: ' + clase.schedule, 'Profesor: ' + clase.professor, 'Cupos: ' + clase.slots]
        .filter(Boolean).join(' · ')
      : '';
  }

  clasesDisponibles.forEach(function (clase) {
    const option = document.createElement('option');
    option.value = String(clase.id);
    option.textContent = [clase.name, clase.schedule, 'Prof. ' + clase.professor]
      .filter(Boolean).join(' · ');
    select.appendChild(option);
  });

  select.addEventListener('change', mostrarDetallesClase);
  mostrarDetallesClase();
  modal.querySelector('.modal-close').addEventListener('click', closeModal);
  modal.addEventListener('click', function (event) {
    if (event.target === modal) closeModal();
  });

  form.addEventListener('submit', async function (event) {
    event.preventDefault();
    feedback.textContent = '';
    submit.disabled = true;

    try {
      const response = await fetch(API_URL + '/inscripciones/' + encodeURIComponent(inscripcion.id), {
        method: 'PUT',
        credentials: 'include',
        headers: {
          'Content-Type': 'application/json',
          'X-XSRF-TOKEN': await getCsrfTokenAsync()
        },
        body: JSON.stringify({ claseId: Number(select.value) })
      });

      if (!response.ok) {
        feedback.textContent = await parseApiError(response, 'No se pudo modificar la inscripción.');
        return;
      }

      await response.json();
      closeModal();
      await cargarMisInscripciones();
      alert('Inscripción modificada correctamente.');
    } catch (error) {
      console.error('Error al modificar la inscripción:', error);
      feedback.textContent = 'No se pudo conectar con el servidor.';
    } finally {
      submit.disabled = false;
    }
  });

  document.body.appendChild(modal);
  select.focus();
}

async function cargarMisInscripciones() {
  const lista = document.getElementById('inscripciones-list');

  if (!lista) {
    return;
  }

  const currentUserId = Number(localStorage.getItem('sportcourt_user_id'));
  const esAdmin = getRole() === 'ADMIN';

  if (!currentUserId && !esAdmin) {
    lista.innerHTML = '<p class="text-gray-500">No hay un usuario identificado.</p>';
    return;
  }

  try {
    const respuesta = await fetch(API_URL + '/inscripciones', {
      credentials: 'include'
    });

    if (!respuesta.ok) {
      throw new Error('Error HTTP: ' + respuesta.status);
    }

    const inscripciones = asArray(await respuesta.json(), 'GET /inscripciones');
    const pagosResponse = await fetch(API_URL + '/pagos', { credentials: 'include' });
    const pagos = pagosResponse.ok ? asArray(await pagosResponse.json(), 'GET /pagos') : [];

    const misInscripciones = inscripciones
      .filter(function (i) {
        return esAdmin || Number(i.usuarioId) === currentUserId;
      });

    if (misInscripciones.length === 0) {
      lista.innerHTML = '<p class="text-gray-500">No tienes inscripciones.</p>';
      return;
    }

    lista.innerHTML = misInscripciones.map(function (i) {
      const pago = pagos.find(function (p) { return Number(p.inscripcionId) === Number(i.id); });

      const acciones = i.estado === 'inscrita'
        ? '<button type="button" class="modificar-inscripcion-btn mt-2 mr-2 text-blue-600 hover:text-blue-800" data-id="' + escapeHtml(i.id) + '">Modificar</button>' +
          '<button type="button" class="cancelar-inscripcion-btn mt-2 mr-2 text-red-600 hover:text-red-800" data-id="' + escapeHtml(i.id) + '">' +
          'Cancelar inscripción' +
          '</button>' +
          '<button type="button" class="eliminar-inscripcion-btn mt-2 text-red-800 hover:text-red-900" data-id="' + escapeHtml(i.id) + '">Eliminar inscripción</button>' +
          (pago && (pago.estado === 'PENDIENTE' || pago.estado === 'RECHAZADO')
            ? '<button type="button" class="pago-inscripcion-btn mt-2" data-id="' + pago.id + '">' +
              (pago.estado === 'RECHAZADO' ? 'Reenviar comprobante Yape' : 'Completar pago Yape') + '</button>' : '')
        : '';

      return '<div class="mb-3 p-4 bg-white border rounded-lg">' +
        '<p class="font-semibold">Clase #' + escapeHtml(i.claseId) +
        (i.claseNombre ? ' — ' + escapeHtml(i.claseNombre) : '') + '</p>' +
        '<p class="text-sm text-gray-500">Fecha de inscripción: ' + escapeHtml(i.fecha) + '</p>' +
        '<p>Estado: ' + escapeHtml(i.estado) + ' · Pago: ' + escapeHtml(pago ? pago.estado : 'No disponible para operaciones antiguas') + '</p>' +
        (pago ? '<p>Importe: S/ ' + Number(pago.importe).toFixed(2) + '</p>' +
          '<a class="button-secondary" href="comprobante.html?id=' + encodeURIComponent(pago.id) + '">Ver comprobante imprimible</a>' : '') +
        acciones +
        '</div>';
    }).join('');

    lista.querySelectorAll('.modificar-inscripcion-btn').forEach(function (boton) {
      boton.addEventListener('click', function () {
        const inscripcion = misInscripciones.find(function (item) {
          return String(item.id) === boton.dataset.id;
        });
        if (inscripcion) abrirModalCambioClase(inscripcion);
      });
    });

    lista.querySelectorAll('.cancelar-inscripcion-btn').forEach(function (boton) {
      boton.addEventListener('click', function () {
        cancelarInscripcion(Number(this.dataset.id));
      });
    });

    lista.querySelectorAll('.eliminar-inscripcion-btn').forEach(function (boton) {
      boton.addEventListener('click', function () {
        eliminarInscripcion(Number(this.dataset.id));
      });
    });
    lista.querySelectorAll('.pago-inscripcion-btn').forEach(function (boton) {
      boton.addEventListener('click', async function () {
        try { await abrirDialogoPagoYape(boton.dataset.id); }
        catch (error) { alert(error.message || 'No se pudo abrir el pago.'); }
      });
    });

  } catch (error) {
    console.error('Error al cargar mis inscripciones:', error);
    lista.innerHTML = '<p class="text-red-500">No se pudieron cargar las inscripciones.</p>';
  }
}

async function eliminarInscripcion(id) {
  if (!confirm('¿Estás seguro de que deseas eliminar definitivamente esta inscripción? Esta acción no se puede deshacer.')) {
    return;
  }

  try {
    const respuesta = await fetch(API_URL + '/inscripciones/' + id, {
      method: 'DELETE',
      credentials: 'include',
      headers: {
        'X-XSRF-TOKEN': await getCsrfTokenAsync()
      }
    });

    if (!respuesta.ok) {
      alert(await parseApiError(respuesta, 'No se pudo eliminar la inscripción.'));
      return;
    }

    await cargarMisInscripciones();
    alert('Inscripción eliminada correctamente.');
  } catch (error) {
    console.error('Error al eliminar inscripción:', error);
    alert('No se pudo eliminar la inscripción.');
  }
}

async function cancelarInscripcion(id) {
  if (!confirm('¿Estás seguro de que deseas cancelar esta inscripción?')) {
    return;
  }

  try {
    const respuesta = await fetch(API_URL + '/inscripciones/' + id + '/cancelar', {
      method: 'PUT',
      credentials: 'include',
      headers: {
        'X-XSRF-TOKEN': await getCsrfTokenAsync()
      }
    });

    if (!respuesta.ok) {
      const error = await respuesta.text();
      throw new Error(error || 'No se pudo cancelar la inscripción');
    }

    alert('Inscripción cancelada correctamente');

    cargarMisInscripciones();

  } catch (error) {
    console.error('Error al cancelar inscripción:', error);
    alert('No se pudo cancelar la inscripción');
  }
}

// ---------------------------------------------
// Perfil: muestra los datos de la sesión actual
// ---------------------------------------------
if (document.body.dataset.page === 'perfil') {
  cargarReservasDesdeAPI().then(function () {
    const profileName = document.getElementById('perfil-name');
    const profileEmail = document.getElementById('perfil-email');
    const profileAvatar = document.getElementById('perfil-avatar');
    const profileReservations = document.getElementById('perfil-reservas-count');
    const profileSpent = document.getElementById('perfil-total-gastado');
    const currentEmail = localStorage.getItem('sportcourt_user') || '';
    const currentName = getUserName();
    if (profileName) profileName.textContent = currentName;
    if (profileEmail) profileEmail.textContent = currentEmail || 'Sin correo';
    if (profileAvatar) profileAvatar.textContent = (currentName || 'U').charAt(0).toUpperCase();
    const currentUserId = localStorage.getItem('sportcourt_user_id');

    const userReservations = getReservations().filter(function (r) {
      return String(r.usuarioId) === String(currentUserId);
    });

    const totalSpent = userReservations
      .filter(function (r) { return r.status !== 'cancelada'; })
      .reduce(function (sum, r) { return sum + Number(r.price || 0); }, 0);
    if (profileReservations) profileReservations.textContent = userReservations.length;
    if (profileSpent) profileSpent.textContent = 'S/ ' + totalSpent;
    const profileClasses = document.querySelector('#perfil-clases-count');

    fetch(API_URL + '/inscripciones', {
      credentials: 'include'
    })
      .then(function (respuesta) {
        if (!respuesta.ok) {
          throw new Error('Error HTTP: ' + respuesta.status);
        }
        return respuesta.json();
      })
      .then(function (inscripciones) {
        const misInscripciones = inscripciones.filter(function (i) {
          return String(i.usuarioId) === String(currentUserId)
            && i.estado === 'inscrita';
        });

        if (profileClasses) {
          profileClasses.textContent = misInscripciones.length;
        }
      })
      .catch(function (error) {
        console.error('Error al cargar las clases inscritas:', error);
      });
  });
}


// ---------------------------------------------
// Cerrar sesión -> vuelve a Login
// ---------------------------------------------
const logoutBtn = document.getElementById('logout-btn');
if (logoutBtn) {
  logoutBtn.addEventListener('click', async function (e) {
    e.preventDefault();
    // Invalida la sesión HTTP en el backend; aunque falle la conexión, se
    // limpia el estado local y se vuelve al login.
    try {
      await fetch(API_URL + '/logout', {
        method: 'POST',
        credentials: 'include',
        headers: { 'X-XSRF-TOKEN': await getCsrfTokenAsync() }
      });
    } catch (error) {
      console.error('No se pudo cerrar la sesión en el servidor:', error);
    }
    localStorage.removeItem('sportcourt_user');
    localStorage.removeItem('sportcourt_user_id');
    localStorage.removeItem('sportcourt_role');
    localStorage.removeItem('sportcourt_user_name');
    window.location.replace('login.html');
  });
}

// Revalida las páginas protegidas al volver con el botón Atrás.
if (document.body.dataset.page === 'reservas' || document.body.dataset.page === 'perfil' || document.body.dataset.page === 'admin') {
  window.addEventListener('pageshow', function () {
    const role = getRole();
    const page = document.body.dataset.page;
    if ((page === 'admin' && role !== 'ADMIN') || ((page === 'reservas' || page === 'perfil') && role === 'invitado')) {
      window.location.replace(page === 'admin' ? 'index.html' : 'login.html');
    }
  });
}

// =================================================
// PANEL ADMIN: datos + CRUD de canchas, clases y reservas
// =================================================
  if (document.body.dataset.page === 'admin' && getRole() === 'ADMIN') {

  // =============================================
  // API BACKEND - CANCHAS
  // =============================================

  let courts = [];

  // Cargar canchas desde MySQL
  cargarCanchasDesdeAPI().then(function (canchas) {
    if (canchas.length > 0) {

      courts = canchas.map(function (c) {
        return {
          id: String(c.id),
          sport: c.sport,
          name: c.name,
          desc: c.description || '',
          location: c.location || '',
          price: Number(c.price),
          capacity: Number(c.capacity),
          image: c.image || '',
          status: c.status
        };
      });

      renderCourts();
    }
  });
  let classes = [];

  // Cargar clases desde MySQL
  cargarClasesDesdeAPI().then(function (clases) {
    if (clases.length > 0) {
      classes = clases.map(mapClaseDesdeAPI);
      renderClasses();
    }
  });

  let reservations = [];

  // Cargar reservas desde MySQL (todas, porque el panel corre como ADMIN)
  async function cargarReservasAdminDesdeAPI() {
    try {
      const [respuestaReservas, respuestaCanchas, respuestaUsuarios, respuestaPagos] = await Promise.all([
        fetch(API_URL + '/reservas', { credentials: 'include' }),
        fetch(API_URL + '/canchas', { credentials: 'include' }),
        fetch(API_URL + '/usuarios', { credentials: 'include' }),
        fetch(API_URL + '/pagos', { credentials: 'include' })
      ]);

      if (!respuestaReservas.ok || !respuestaCanchas.ok || !respuestaUsuarios.ok || !respuestaPagos.ok) {
        throw new Error('Error HTTP al cargar reservas del panel admin');
      }

      const [reservasRaw, canchasRaw, usuariosRaw, pagosRaw] = await Promise.all([
        respuestaReservas.json(),
        respuestaCanchas.json(),
        respuestaUsuarios.json(),
        respuestaPagos.json()
      ]);

      const reservas = asArray(reservasRaw, 'GET /reservas (admin)');
      const canchas = asArray(canchasRaw, 'GET /canchas (admin)');
      const usuarios = asArray(usuariosRaw, 'GET /usuarios (admin)');
      const pagos = asArray(pagosRaw, 'GET /pagos (admin)');

      return reservas.map(function (r) {
        const cancha = canchas.find(function (c) { return String(c.id) === String(r.canchaId); });
        const usuario = usuarios.find(function (u) { return String(u.id) === String(r.usuarioId); });
        const pago = pagos.find(function (p) { return Number(p.reservaId) === Number(r.id); });

        return {
          id: String(r.id),
          user: usuario ? (usuario.nombre + ' (' + usuario.email + ')') : ('Usuario #' + r.usuarioId),
          item: cancha ? cancha.name : ('Cancha #' + r.canchaId),
          date: r.fecha,
          time: String(r.horaInicio).slice(0, 5) + ' — ' + String(r.horaFin).slice(0, 5),
          price: pago ? Number(pago.importe) : (cancha ? Number(cancha.price) : 0),
          status: r.estado,
          paymentStatus: pago ? pago.estado : 'SIN PAGO',
          paymentId: pago ? pago.id : null
        };
      });

    } catch (error) {
      console.error('Error al cargar reservas (panel admin):', error);
      return [];
    }
  }

  cargarReservasAdminDesdeAPI().then(function (data) {
    reservations = data;
    renderReservations();
  });

  // ---- Tabs ----
  const adminTabs = document.querySelectorAll('.admin-tab');
  const adminPanels = document.querySelectorAll('.admin-panel');
  adminTabs.forEach(function (tab) {
    tab.addEventListener('click', function () {
      adminTabs.forEach(function (t) { t.classList.remove('active'); });
      adminPanels.forEach(function (p) { p.classList.remove('active'); });
      tab.classList.add('active');
      document.getElementById('panel-' + tab.dataset.tab).classList.add('active');
      if (tab.dataset.tab === 'inscripciones') cargarInscripcionesAdmin();
      if (tab.dataset.tab === 'pagos') cargarPagosPendientesAdmin();
    });
  });

  async function cargarPagosPendientesAdmin() {
    const body = document.getElementById('admin-payments-body');
    try {
      const response = await fetch(API_URL + '/pagos/pendientes', { credentials: 'include' });
      if (!response.ok) throw new Error('No se pudieron cargar los pagos pendientes.');
      const pagos = asArray(await response.json(), 'GET /pagos/pendientes');
      body.innerHTML = pagos.length ? pagos.map(function (p) {
        const operation = p.tipoOperacion === 'RESERVA'
          ? 'Reserva #' + p.reservaId + ' · ' + p.concepto + ' · ' + p.fechaOperacion + ' ' + p.horaInicio
          : 'Inscripción #' + p.inscripcionId + ' · ' + p.concepto + ' · ' + p.profesor;
        return '<tr><td>' + escapeHtml(p.codigo) + '</td><td>' + escapeHtml(p.cliente) + '<br>' + escapeHtml(p.email) +
          '</td><td>' + escapeHtml(operation) + '</td><td>S/ ' + Number(p.importe).toFixed(2) + '</td>' +
          '<td>' + escapeHtml(p.numeroOperacion) + '</td><td>' +
          (p.comprobanteDisponible ? '<a target="_blank" rel="noopener noreferrer" href="' + API_URL + '/pagos/' + p.id + '/comprobante">Abrir imagen</a>' : 'Falta imagen') +
          '</td><td><button class="confirm-payment-btn" data-id="' + p.id + '">Confirmar</button> ' +
          '<button class="reject-payment-btn" data-id="' + p.id + '">Rechazar</button></td></tr>';
      }).join('') : '<tr><td colspan="7">No hay pagos pendientes de validación.</td></tr>';
    } catch (error) {
      console.error('Error al cargar pagos pendientes:', error);
      body.innerHTML = '<tr><td colspan="7">No se pudieron cargar los pagos pendientes.</td></tr>';
    }
  }

  async function cargarInscripcionesAdmin() {
    const body = document.getElementById('admin-enrollments-body');
    try {
      const [inscripcionesResponse, pagosResponse] = await Promise.all([
        fetch(API_URL + '/inscripciones', { credentials: 'include' }),
        fetch(API_URL + '/pagos', { credentials: 'include' })
      ]);
      if (!inscripcionesResponse.ok || !pagosResponse.ok) throw new Error('No se pudieron cargar las inscripciones.');
      const [inscripcionesRaw, pagosRaw] = await Promise.all([inscripcionesResponse.json(), pagosResponse.json()]);
      const inscripciones = asArray(inscripcionesRaw, 'GET /inscripciones (admin)');
      const pagos = asArray(pagosRaw, 'GET /pagos (admin)');
      body.innerHTML = inscripciones.length ? inscripciones.map(function (i) {
        const pago = pagos.find(function (p) { return Number(p.inscripcionId) === Number(i.id); });
        const stateOptions = i.estado === 'inscrita'
          ? '<option value="cancelada">Cancelar</option>' + (pago && pago.estado === 'PAGADO' ? '<option value="finalizada">Finalizar</option>' : '')
          : (i.estado === 'cancelada' && pago && pago.estado === 'PAGADO' ? '<option value="inscrita">Reactivar</option>' : '');
        return '<tr><td>' + escapeHtml(pago ? pago.cliente : ('Usuario #' + i.usuarioId)) + '</td>' +
          '<td>' + escapeHtml(i.claseNombre || ('Clase #' + i.claseId)) + '</td>' +
          '<td>' + escapeHtml(pago ? (pago.horarioClase + ' · ' + pago.profesor) : '—') + '</td>' +
          '<td>' + (pago ? 'S/ ' + Number(pago.importe).toFixed(2) + ' · ' + escapeHtml(pago.estado) : '—') + '</td>' +
          '<td>' + escapeHtml(i.estado) + '</td><td>' +
          (stateOptions ? '<select class="admin-inscription-state" data-id="' + i.id + '">' + stateOptions + '</select>' +
            '<button class="save-inscription-state" data-id="' + i.id + '">Actualizar</button>' : '') +
          (pago ? ' <a href="comprobante.html?id=' + pago.id + '">Comprobante</a>' : '') +
          '</td></tr>';
      }).join('') : '<tr><td colspan="6">No hay inscripciones registradas.</td></tr>';
    } catch (error) {
      console.error('Error al cargar inscripciones administrativas:', error);
      body.innerHTML = '<tr><td colspan="6">No se pudieron cargar las inscripciones.</td></tr>';
    }
  }

  // ---- Render: Canchas ----
  const courtsAdminGrid = document.getElementById('admin-courts-grid');
  function renderCourts() {
    courtsAdminGrid.innerHTML = courts.map(function (c) {
      return '<div class="admin-item-card" data-id="' + c.id + '">' +
        '<div class="admin-item-media" style="background-image:url(\'' + escapeHtml(c.image) + '\')">' +
        '<span class="item-tag">' + escapeHtml(etiquetaDeporte(c.sport)) + '</span>' +
        '</div>' +
        '<div class="admin-item-body">' +
        '<h3>' + escapeHtml(c.name) + '</h3>' +
        '<p class="item-sub">' + escapeHtml(c.status.replace('_', ' ')) + ' · ' + (Number(c.capacity) > 0 ? 'hasta ' + c.capacity + ' personas' : 'capacidad no indicada') + '</p>' +
        '<div class="item-price">S/ ' + c.price + ' /hora</div>' +
        '<div class="admin-item-actions">' +
        '<button class="edit-item-btn" data-type="court" data-id="' + c.id + '">Editar</button>' +
        '<button class="delete-item-btn" data-type="court" data-id="' + c.id + '">Eliminar</button>' +
        '</div>' +
        '</div>' +
        '</div>';
    }).join('');
  }

  // ---- Render: Clases ----
  const classesAdminGrid = document.getElementById('admin-classes-grid');
  function renderClasses() {
    classesAdminGrid.innerHTML = classes.map(function (k) {
      return '<div class="admin-item-card" data-id="' + k.id + '">' +
        '<div class="admin-item-icon">' + escapeHtml(k.icon) + '</div>' +
        '<div class="admin-item-body">' +
        '<h3>' + escapeHtml(k.name) + '</h3>' +
        '<p class="item-sub">' + escapeHtml(k.level) + ' · ' + escapeHtml(k.schedule) + ' · ' + k.slots + ' cupos</p>' +
        '<div class="item-price">S/ ' + k.price + ' /mes</div>' +
        '<div class="admin-item-actions">' +
        '<button class="edit-item-btn" data-type="class" data-id="' + k.id + '">Editar</button>' +
        '<button class="delete-item-btn" data-type="class" data-id="' + k.id + '">Eliminar</button>' +
        '</div>' +
        '</div>' +
        '</div>';
    }).join('');
  }

  // ---- Render: Reservas ----
  const reservationsTableBody = document.getElementById('admin-reservations-body');
  function renderReservations() {
    reservationsTableBody.innerHTML = reservations.map(function (r) {
      const cancelada = r.status === 'cancelada';
      return '<tr data-id="' + r.id + '">' +
        '<td>' + escapeHtml(r.user) + '</td>' +
        '<td>' + escapeHtml(r.item) + '</td>' +
        '<td>' + escapeHtml(r.date) + '<br><span style="color:var(--muted);font-size:0.8rem;">' + escapeHtml(r.time) + '</span></td>' +
        '<td>S/ ' + r.price + '</td>' +
        '<td>' + escapeHtml(r.status) + '<br><small>Pago: ' + escapeHtml(r.paymentStatus) + '</small></td>' +
        '<td>' +
        (cancelada ? '' : '<button class="cancel-item-btn" data-type="reservation" data-id="' + r.id + '">Cancelar</button> ') +
        (r.status !== 'completada' && r.paymentStatus === 'PAGADO'
          ? '<select class="admin-reservation-state" data-id="' + r.id + '"><option value="completada">Completada</option>' +
            (cancelada ? '<option value="confirmada">Confirmada</option>' : '') + '</select>' +
            '<button class="save-reservation-state" data-id="' + r.id + '">Actualizar estado</button>' : '') +
        '</td>' +
        '</tr>';
    }).join('');
  }

  function renderAll() {
    renderCourts();
    renderClasses();
    renderReservations();
  }
  renderAll();

  // ---- Formulario (agregar / editar) ----
  const formPanel = document.getElementById('form-panel');
  const formPanelInner = document.getElementById('form-panel-inner');

  async function openCourtForm(existing) {
    let deportes;
    try {
      deportes = await cargarCatalogoDesdeAPI('deportes');
      if (!deportes.length) throw new Error('El catálogo de deportes está vacío.');
    } catch (error) {
      console.error('Error al cargar deportes para el formulario:', error);
      alert('No se pudo cargar el catálogo de deportes. Intenta nuevamente.');
      return;
    }
    const c = existing || { sport: 'fulbito', name: '', desc: '', location: '', price: '', capacity: '', image: '', status: 'disponible' };
    formPanelInner.innerHTML =
      '<h2>' + (existing ? 'Editar cancha' : 'Agregar cancha') + '</h2>' +
      '<form id="item-form">' +
      '<div class="field"><label>Nombre</label><input type="text" id="f-name" value="' + escapeHtml(c.name) + '" required></div>' +
      '<div class="field"><label>Deporte</label><select id="f-sport" required>' +
      window.SportCourtCatalogosUI.crearOpciones(deportes, c.sport, etiquetaDeporte) +
      '</select></div>' +
      '<div class="field"><label>Ubicación</label><input type="text" id="f-location" value="' + escapeHtml(c.location || '') + '" required></div>' +
      '<div class="field"><label>Descripción</label><input type="text" id="f-desc" value="' + escapeHtml(c.desc || '') + '"></div>' +
      '<div class="field"><label>Precio por hora (S/)</label><input type="number" id="f-price" value="' + c.price + '" required></div>' +
      '<div class="field"><label>Capacidad</label><input type="number" id="f-capacity" value="' + c.capacity + '" required></div>' +
      '<div class="field"><label>URL de imagen</label><input type="text" id="f-image" value="' + escapeHtml(c.image || '') + '"></div>' +
      '<div class="field"><label>Estado</label><select id="f-status">' +
      '<option value="disponible"' + (c.status === 'disponible' ? ' selected' : '') + '>Disponible</option>' +
      '<option value="no_disponible"' + (c.status === 'no_disponible' ? ' selected' : '') + '>No disponible</option>' +
      '</select></div>' +
      '<div class="form-panel-actions">' +
      '<button type="button" class="cancel-form-btn">Cancelar</button>' +
      '<button type="submit" class="save-btn">Guardar</button>' +
      '</div>' +
      '</form>';

    formPanel.classList.add('open');
    document.querySelector('.cancel-form-btn').addEventListener('click', closeForm);
    document.getElementById('item-form').addEventListener('submit', async function (e) {
      e.preventDefault();
      const data = {
        id: existing ? existing.id : 'c' + Date.now(),
        name: document.getElementById('f-name').value,
        sport: document.getElementById('f-sport').value,
        location: document.getElementById('f-location').value,
        desc: document.getElementById('f-desc').value,
        price: Number(document.getElementById('f-price').value),
        capacity: Number(document.getElementById('f-capacity').value),
        image: document.getElementById('f-image').value || 'https://images.unsplash.com/photo-1551958219-acbc608c6377?w=400&q=80',
        status: document.getElementById('f-status').value
      };
      try {
        const metodo = existing ? 'PUT' : 'POST';
        const url = existing
          ? API_URL + '/canchas/' + data.id
          : API_URL + '/canchas';

        const respuesta = await fetch(url, {
          method: metodo,
          credentials: 'include',
          headers: {
            'Content-Type': 'application/json',
            'X-XSRF-TOKEN': await getCsrfTokenAsync()
          },
          body: JSON.stringify({
            sport: data.sport,
            name: data.name,
            location: data.location,
            description: data.desc,
            price: data.price,
            capacity: data.capacity,
            image: data.image,
            status: data.status
          })
        });

        if (!respuesta.ok) {
          alert(await parseApiError(respuesta, 'No se pudo guardar la cancha.'));
          return;
        }

        await respuesta.json();

        const canchas = await cargarCanchasDesdeAPI();

        courts = canchas.map(function (c) {
          return {
            id: String(c.id),
            sport: c.sport,
            name: c.name,
            desc: c.description || '',
            location: c.location || '',
            price: Number(c.price),
            capacity: Number(c.capacity),
            image: c.image || '',
            status: c.status
          };
        });

        renderCourts();
        closeForm();

        alert(
          existing
            ? 'Cancha actualizada correctamente en MySQL.'
            : 'Cancha guardada correctamente en MySQL.'
        );

      } catch (error) {
        console.error('Error al guardar la cancha:', error);
        alert('No se pudo guardar la cancha en MySQL.');
      }
    });
  }

  async function openClassForm(existing) {
    let nivelesClase;
    try {
      nivelesClase = await cargarCatalogoDesdeAPI('niveles-clase');
      if (!nivelesClase.length) throw new Error('El catálogo de niveles de clase está vacío.');
    } catch (error) {
      console.error('Error al cargar niveles para el formulario:', error);
      alert('No se pudo cargar el catálogo de niveles de clase. Intenta nuevamente.');
      return;
    }
    const k = existing || { icon: '⚽', name: '', level: '', schedule: '', professor: '', price: '', slots: '' };
    formPanelInner.innerHTML =
      '<h2>' + (existing ? 'Editar clase' : 'Agregar clase') + '</h2>' +
      '<form id="item-form">' +
      '<div class="field"><label>Nombre</label><input type="text" id="f-name" value="' + escapeHtml(k.name) + '" required></div>' +
      '<div class="field"><label>Emoji / ícono</label><input type="text" id="f-icon" value="' + escapeHtml(k.icon) + '"></div>' +
      '<div class="field"><label>Nivel / edades</label><select id="f-level" required>' +
      window.SportCourtCatalogosUI.crearOpciones(nivelesClase, k.level) +
      '</select></div>' +
      '<div class="field"><label>Horario</label><input type="text" id="f-schedule" value="' + escapeHtml(k.schedule) + '"></div>' +
      '<div class="field"><label>Profesor</label><input type="text" id="f-professor" value="' + escapeHtml(k.professor) + '"></div>' +
      '<div class="field"><label>Precio mensual (S/)</label><input type="number" id="f-price" value="' + k.price + '" required></div>' +
      '<div class="field"><label>Cupos disponibles</label><input type="number" id="f-slots" value="' + k.slots + '" required></div>' +
      '<div class="form-panel-actions">' +
      '<button type="button" class="cancel-form-btn">Cancelar</button>' +
      '<button type="submit" class="save-btn">Guardar</button>' +
      '</div>' +
      '</form>';

    formPanel.classList.add('open');
    document.querySelector('.cancel-form-btn').addEventListener('click', closeForm);
    document.getElementById('item-form').addEventListener('submit', async function (e) {
      e.preventDefault();
      const data = {
        id: existing ? existing.id : 'k' + Date.now(),
        name: document.getElementById('f-name').value,
        icon: document.getElementById('f-icon').value || '⚽',
        level: document.getElementById('f-level').value,
        schedule: document.getElementById('f-schedule').value,
        professor: document.getElementById('f-professor').value,
        price: Number(document.getElementById('f-price').value),
        slots: Number(document.getElementById('f-slots').value)
      };
      try {
        const url = existing
          ? API_URL + '/clases/' + existing.id
          : API_URL + '/clases';

        const method = existing ? 'PUT' : 'POST';

        if (!existing) {
          delete data.id;
        }

        const respuesta = await fetch(url, {
          method: method,
          credentials: 'include',
          headers: {
            'Content-Type': 'application/json',
            'X-XSRF-TOKEN': await getCsrfTokenAsync()
          },
          body: JSON.stringify(data)
        });

        if (!respuesta.ok) {
          alert(await parseApiError(respuesta, 'No se pudo guardar la clase.'));
          return;
        }

        await respuesta.json();

        const clasesActualizadas = await cargarClasesDesdeAPI();

        clasesDesdeAPI = clasesActualizadas.map(mapClaseDesdeAPI);

        classes = clasesDesdeAPI;

        renderClasses();
        closeForm();

        alert(existing
          ? 'Clase actualizada correctamente'
          : 'Clase agregada correctamente'
        );

      } catch (error) {
        console.error('Error al guardar clase:', error);
        alert('No se pudo guardar la clase en MySQL');
      }
    });
  }

  // ---- Usuarios (MySQL vía /api/usuarios) ----
  let users = [];
  const usersTableBody = document.getElementById('admin-users-body');
  let userSearchRequest = 0;

  async function cargarUsuariosAdmin() {
    const requestId = ++userSearchRequest;
    try {
      const busqueda = document.getElementById('admin-user-search').value.trim();
      const consulta = busqueda ? '?q=' + encodeURIComponent(busqueda) : '';
      const respuesta = await fetch(API_URL + '/usuarios' + consulta, { credentials: 'include' });
      if (!respuesta.ok) throw new Error('Error HTTP: ' + respuesta.status);
      const resultado = asArray(await respuesta.json(), 'GET /usuarios (panel usuarios)');
      if (requestId !== userSearchRequest) return;
      users = resultado;
    } catch (error) {
      if (requestId !== userSearchRequest) return;
      console.error('Error al cargar usuarios:', error);
      users = [];
    }
    renderUsers();
  }

  function renderUsers() {
    usersTableBody.innerHTML = users.map(function (u) {
      const perfil = normalizarPerfilUI(u.rol);
      const nombre = [u.nombres, u.apellidos].filter(Boolean).join(' ') || u.nombre || '';
      return '<tr data-id="' + u.id + '">' +
        '<td>' + escapeHtml(u.dni || '') + '</td>' +
        '<td>' + escapeHtml(u.usuario || '') + '</td>' +
        '<td>' + escapeHtml(nombre) + '</td>' +
        '<td>' + escapeHtml(u.email) + '</td>' +
        '<td>' + escapeHtml(perfil === 'ADMIN' ? 'Administrador' : 'Cliente') + '</td>' +
        '<td>' + escapeHtml(u.estado || 'ACTIVO') + '</td>' +
        '<td><button class="edit-item-btn" data-type="user" data-id="' + u.id + '">Editar</button></td>' +
        '</tr>';
    }).join('');
  }

  cargarUsuariosAdmin();

  let userSearchTimer;
  document.getElementById('admin-user-search').addEventListener('input', function () {
    clearTimeout(userSearchTimer);
    userSearchTimer = setTimeout(cargarUsuariosAdmin, 250);
  });

  function openUserForm(existing) {
    const u = existing || {
      dni: '', nombres: '', apellidos: '', usuario: '', nombre: '',
      email: '', rol: 'CLIENTE', estado: 'ACTIVO'
    };
    const perfil = normalizarPerfilUI(u.rol);
    formPanelInner.innerHTML =
      '<h2>' + (existing ? 'Editar usuario' : 'Agregar usuario') + '</h2>' +
      '<form id="item-form" novalidate>' +
      '<div class="field"><label>DNI</label><input type="text" id="f-dni" inputmode="numeric" maxlength="8" value="' + escapeHtml(u.dni || '') + '" required></div>' +
      '<div class="field"><label>Nombres</label><input type="text" id="f-nombres" maxlength="100" value="' + escapeHtml(u.nombres || '') + '" required></div>' +
      '<div class="field"><label>Apellidos</label><input type="text" id="f-apellidos" maxlength="100" value="' + escapeHtml(u.apellidos || '') + '" required></div>' +
      '<div class="field"><label>Nombre de usuario</label><input type="text" id="f-usuario" maxlength="50" value="' + escapeHtml(u.usuario || '') + '" required></div>' +
      '<div class="field"><label>Perfil</label><select id="f-rol">' +
      '<option value="CLIENTE"' + (perfil !== 'ADMIN' ? ' selected' : '') + '>Cliente</option>' +
      '<option value="ADMIN"' + (perfil === 'ADMIN' ? ' selected' : '') + '>Administrador</option>' +
      '</select></div>' +
      '<div class="field"><label>Estado</label><select id="f-estado">' +
      '<option value="ACTIVO"' + ((u.estado || 'ACTIVO').toUpperCase() === 'ACTIVO' ? ' selected' : '') + '>Activo</option>' +
      '<option value="INACTIVO"' + ((u.estado || '').toUpperCase() === 'INACTIVO' ? ' selected' : '') + '>Inactivo</option>' +
      '</select></div>' +
      '<div class="field"><label>Correo</label><input type="email" id="f-email" value="' + escapeHtml(u.email) + '" required>' +
      '<p id="f-email-error" style="color:#dc2626;font-size:0.8rem;margin-top:0.25rem;"></p></div>' +
      '<div class="field"><label>Contraseña' + (existing ? ' (dejar vacío para no cambiarla)' : '') + '</label>' +
      '<input type="password" id="f-password"' + (existing ? '' : ' required') + '></div>' +
      '<div class="form-panel-actions">' +
      '<button type="button" class="cancel-form-btn">Cancelar</button>' +
      '<button type="submit" class="save-btn">Guardar</button>' +
      '</div>' +
      '</form>';

    formPanel.classList.add('open');
    document.querySelector('.cancel-form-btn').addEventListener('click', closeForm);

    const emailInput = document.getElementById('f-email');
    const rolSelect = document.getElementById('f-rol');
    const emailError = document.getElementById('f-email-error');

    // Mensaje inmediato mientras se escribe el correo o se cambia el rol
    function mostrarErrorEmail() {
      emailError.textContent = emailInput.value.trim()
        ? validarEmailSegunRol(emailInput.value, rolSelect.value)
        : '';
    }
    emailInput.addEventListener('input', mostrarErrorEmail);
    rolSelect.addEventListener('change', mostrarErrorEmail);

    document.getElementById('item-form').addEventListener('submit', async function (e) {
      e.preventDefault();

      const data = {
        dni: document.getElementById('f-dni').value.trim(),
        nombres: document.getElementById('f-nombres').value.trim(),
        apellidos: document.getElementById('f-apellidos').value.trim(),
        usuario: document.getElementById('f-usuario').value.trim(),
        nombre: document.getElementById('f-nombres').value.trim() + ' ' + document.getElementById('f-apellidos').value.trim(),
        email: emailInput.value.trim(),
        rol: rolSelect.value,
        estado: document.getElementById('f-estado').value,
        password: document.getElementById('f-password').value
      };

      if (!/^\d{8}$/.test(data.dni)) {
        alert('El DNI debe tener ocho dígitos.');
        return;
      }
      if (!data.nombres || !data.apellidos || !data.usuario) {
        alert('Completa nombres, apellidos y nombre de usuario.');
        return;
      }
      const errorEmail = validarEmailSegunRol(data.email, data.rol);
      if (errorEmail) {
        emailError.textContent = errorEmail;
        return;
      }
      if (!existing && !data.password) {
        alert('La contraseña es requerida.');
        return;
      }
      if (existing && !data.password) {
        delete data.password;
      }

      try {
        const respuesta = await fetch(
          existing ? API_URL + '/usuarios/' + existing.id : API_URL + '/usuarios', {
          method: existing ? 'PUT' : 'POST',
          credentials: 'include',
          headers: {
            'Content-Type': 'application/json',
            'X-XSRF-TOKEN': await getCsrfTokenAsync()
          },
          body: JSON.stringify(data)
        });

        if (!respuesta.ok) {
          alert(await parseApiError(respuesta, 'No se pudo guardar el usuario.'));
          return;
        }

        await respuesta.json();
        await cargarUsuariosAdmin();
        closeForm();

        alert(existing
          ? 'Usuario actualizado correctamente en MySQL.'
          : 'Usuario creado correctamente en MySQL.');

      } catch (error) {
        console.error('Error al guardar el usuario:', error);
        alert('No se pudo guardar el usuario en MySQL.');
      }
    });
  }

  function closeForm() {
    formPanel.classList.remove('open');
    formPanelInner.innerHTML = '';
  }

  // Botón "Agregar" según la pestaña activa
  document.getElementById('add-court-btn').addEventListener('click', function () { openCourtForm(null); });
  document.getElementById('add-class-btn').addEventListener('click', function () { openClassForm(null); });
  document.getElementById('add-user-btn').addEventListener('click', function () { openUserForm(null); });

  // Delegación de eventos: editar / eliminar (se re-renderiza el DOM cada vez)
  document.addEventListener('click', async function (e) {
    const editBtn = e.target.closest('.edit-item-btn');
    const delBtn = e.target.closest('.delete-item-btn');
    const cancelBtn = e.target.closest('.cancel-item-btn');
    const saveReservationState = e.target.closest('.save-reservation-state');
    const saveInscriptionState = e.target.closest('.save-inscription-state');
    const confirmPayment = e.target.closest('.confirm-payment-btn');
    const rejectPayment = e.target.closest('.reject-payment-btn');

    if (saveReservationState || saveInscriptionState) {
      const isReservation = Boolean(saveReservationState);
      const button = saveReservationState || saveInscriptionState;
      const select = document.querySelector((isReservation ? '.admin-reservation-state' : '.admin-inscription-state') +
        '[data-id="' + button.dataset.id + '"]');
      const resource = isReservation ? 'reservas' : 'inscripciones';
      const state = select.value;
      try {
        const response = await fetch(API_URL + '/' + resource + '/' + button.dataset.id + '/estado', {
          method: 'PUT',
          credentials: 'include',
          headers: { 'Content-Type': 'application/json', 'X-XSRF-TOKEN': await getCsrfTokenAsync() },
          body: JSON.stringify({ estado: state })
        });
        if (!response.ok) {
          alert(await parseApiError(response, 'No se pudo actualizar el estado.'));
          return;
        }
        if (isReservation) {
          reservations = await cargarReservasAdminDesdeAPI();
          renderReservations();
        } else {
          await cargarInscripcionesAdmin();
        }
      } catch (error) {
        console.error('Error al actualizar estado:', error);
        alert('No se pudo conectar con el servidor.');
      }
      return;
    }

    if (confirmPayment || rejectPayment) {
      const id = (confirmPayment || rejectPayment).dataset.id;
      let action = 'confirmar';
      let body = {};
      if (rejectPayment) {
        action = 'rechazar';
        const motivo = window.prompt('Motivo del rechazo (opcional):');
        if (motivo === null) return;
        body = { motivo: motivo };
      } else if (!confirm('Confirma que revisaste los datos de Yape y que el pago corresponde al importe indicado.')) {
        return;
      }
      try {
        const response = await fetch(API_URL + '/pagos/' + id + '/' + action, {
          method: 'PUT',
          credentials: 'include',
          headers: { 'Content-Type': 'application/json', 'X-XSRF-TOKEN': await getCsrfTokenAsync() },
          body: JSON.stringify(body)
        });
        if (!response.ok) {
          alert(await parseApiError(response, 'No se pudo validar el pago.'));
          return;
        }
        await cargarPagosPendientesAdmin();
        await cargarInscripcionesAdmin();
        reservations = await cargarReservasAdminDesdeAPI();
        renderReservations();
      } catch (error) {
        console.error('Error al validar pago:', error);
        alert('No se pudo conectar con el servidor.');
      }
      return;
    }

    if (cancelBtn && cancelBtn.dataset.type === 'reservation') {
      const id = cancelBtn.dataset.id;

      if (!confirm('¿Seguro que deseas cancelar esta reserva?')) {
        return;
      }

      try {
        const respuesta = await fetch(API_URL + '/reservas/' + id + '/cancelar', {
          method: 'PUT',
          credentials: 'include',
          headers: {
            'X-XSRF-TOKEN': await getCsrfTokenAsync()
          }
        });

        if (!respuesta.ok) {
          alert(await parseApiError(respuesta, 'No se pudo cancelar la reserva.'));
          return;
        }

        reservations = await cargarReservasAdminDesdeAPI();
        renderReservations();

        alert('Reserva cancelada correctamente.');

      } catch (error) {
        console.error('Error al cancelar la reserva:', error);
        alert('No se pudo cancelar la reserva.');
      }
    }

    if (editBtn) {
      const id = editBtn.dataset.id;
      if (editBtn.dataset.type === 'court') {
        openCourtForm(courts.find(function (c) { return c.id === id; }));
      } else if (editBtn.dataset.type === 'class') {
        const clase = clasesDesdeAPI.find(function (k) {
          return String(k.id) === String(id);
        });

        openClassForm(clase);
      } else if (editBtn.dataset.type === 'user') {
        openUserForm(users.find(function (u) {
          return String(u.id) === String(id);
        }));
      }
    }

    if (delBtn) {
      const id = delBtn.dataset.id;

      // =========================
      // ELIMINAR CANCHA
      // =========================
      if (delBtn.dataset.type === 'court') {

        if (!confirm('¿Seguro que deseas eliminar esta cancha?')) {
          return;
        }

        try {
          const respuesta = await fetch(API_URL + '/canchas/' + id, {
            method: 'DELETE',
            credentials: 'include',
            headers: {
              'X-XSRF-TOKEN': await getCsrfTokenAsync()
            }
          });

          if (!respuesta.ok) {
            alert(await parseApiError(respuesta, 'No se pudo eliminar la cancha.'));
            return;
          }

          courts = courts.filter(function (c) {
            return String(c.id) !== String(id);
          });

          renderCourts();

          alert('Cancha eliminada correctamente de MySQL.');

        } catch (error) {
          console.error('Error al eliminar la cancha:', error);
          alert('No se pudo eliminar la cancha de MySQL.');
        }

        // =========================
        // ELIMINAR CLASE
        // =========================
      } else if (delBtn.dataset.type === 'class') {

        if (!confirm('¿Seguro que deseas eliminar esta clase?')) {
          return;
        }

        try {
          const respuesta = await fetch(API_URL + '/clases/' + id, {
            method: 'DELETE',
            credentials: 'include',
            headers: {
              'X-XSRF-TOKEN': await getCsrfTokenAsync()
            }
          });

          if (!respuesta.ok) {
            alert(await parseApiError(respuesta, 'No se pudo eliminar la clase.'));
            return;
          }

          const clasesActualizadas = await cargarClasesDesdeAPI();

          clasesDesdeAPI = clasesActualizadas.map(mapClaseDesdeAPI);

          classes = clasesDesdeAPI;

          renderClasses();

          alert('Clase eliminada correctamente de MySQL.');

        } catch (error) {
          console.error('Error al eliminar la clase:', error);
          alert('No se pudo eliminar la clase de MySQL.');
        }

        // =========================
        // ELIMINAR RESERVA
        // =========================
      } else if (delBtn.dataset.type === 'reservation') {

        if (!confirm('¿Seguro que deseas eliminar esta reserva?')) {
          return;
        }

        try {
          const respuesta = await fetch(API_URL + '/reservas/' + id, {
            method: 'DELETE',
            credentials: 'include',
            headers: {
              'X-XSRF-TOKEN': await getCsrfTokenAsync()
            }
          });

          if (!respuesta.ok) {
            alert(await parseApiError(respuesta, 'No se pudo eliminar la reserva.'));
            return;
          }

          reservations = await cargarReservasAdminDesdeAPI();
          renderReservations();

          alert('Reserva eliminada correctamente de MySQL.');

        } catch (error) {
          console.error('Error al eliminar la reserva:', error);
          alert('No se pudo eliminar la reserva de MySQL.');
        }
      }
    }
  });

  // Cerrar el formulario haciendo clic fuera de él
  formPanel.addEventListener('click', function (e) {
    if (e.target === formPanel) closeForm();
  });
}
