# Manual de Usuario — SportCourt 2.0

Guía de uso de la plataforma según el rol de la persona que ingresa. No requiere
conocimientos técnicos.

---

## 1. Visitante (sin iniciar sesión)

Al entrar a la página principal (`index.html`) sin haber iniciado sesión, puedes:

- Ver la información pública del sitio.
- Ir a **Canchas** y ver el listado completo, con filtro por deporte (Fulbito, Fútbol,
  Tenis, Piscina) y buscador por nombre.
- Ir a **Clases** y ver el listado de clases disponibles.
- Ir a **Iniciar sesión** desde el botón superior derecho.

Si intentas **reservar una cancha**, **inscribirte a una clase**, o entrar directamente
a "Mis Reservas" o "Perfil" sin haber iniciado sesión, la aplicación te redirige
automáticamente a la pantalla de login.

## 2. Usuario (con cuenta)

### Iniciar sesión

1. Entra a **Login** e ingresa tu correo y contraseña.
2. Si los datos son correctos, entras a la página principal ya identificado (tu nombre
   aparece arriba a la derecha).
3. Si el correo o la contraseña son incorrectos, verás el mensaje de error debajo del
   formulario.

También puedes entrar como **invitado** desde el link correspondiente en la pantalla
de login, sin necesidad de cuenta (mismos permisos que un Visitante).

### Crear una cuenta

Desde el formulario de registro debes proporcionar los datos personales requeridos,
DNI, nombre de usuario, correo y contraseña. El sistema envía un código al correo
para completar la verificación antes de crear la cuenta.

### Recuperar la contraseña

Puedes solicitar un código de recuperación desde la opción correspondiente en Login.
El código tiene un tiempo de validez limitado y debe introducirse junto con la nueva
contraseña para restablecerla.

### Reservar una cancha

1. Ve a **Canchas** y elige una cancha marcada como **Disponible**.
2. Haz clic en **Reservar cancha**.
3. Elige una fecha (no puede ser anterior a hoy) y un horario libre — los horarios ya
   ocupados aparecen deshabilitados.
4. Confirma la operación. El servidor vuelve a validar el horario y calcula el importe
   usando el precio por hora y la duración; si otra persona ocupó el horario, la reserva
   se rechaza y se muestra el error.
5. Se guarda la reserva y se crea un pago Yape `PENDIENTE`. Revisa el importe exacto,
   el número o QR oficial que haya configurado el negocio y las instrucciones.
6. Realiza la transferencia fuera de SportCourt, anota el número de operación y adjunta
   una imagen PNG/JPEG del comprobante. No ingreses claves, OTP ni contraseñas bancarias.
7. El envío deja el pago `PENDIENTE_VALIDACION`; **no** confirma el pago. Espera la
   revisión manual del administrador. Solo tras la aprobación aparece `PAGADO`.
8. Desde **Mis Reservas**, abre **Ver comprobante** para consultar el comprobante
   interno, imprimirlo o elegir “Guardar como PDF” en el diálogo del navegador.

### Ver y cancelar mis reservas

1. Ve a **Mis Reservas**.
2. Usa las pestañas de estado y revisa cancha, fecha, horario, importe y estado de pago.
3. Puedes abrir el comprobante de una operación para volver a imprimirlo/guardarlo como
   PDF. La pantalla consulta la información guardada en el backend y muestra el estado
   real; no declara `PAGADO` antes de la validación.
4. Para cancelar, utiliza la acción disponible y confirma. Una operación no pagada pasa
   a `CANCELADO`; no se realiza un reembolso automático de pagos ya validados.

### Inscribirse a una clase

1. Ve a **Clases** y elige una clase.
2. Haz clic en **Inscribirme**. El backend controla cupos disponibles y evita una
   segunda inscripción activa del mismo cliente a la misma clase.
3. Al inscribirte se guarda la operación y se crea el pago Yape `PENDIENTE` por el
   precio de la clase. Revisa los datos oficiales de pago.
4. Transfiere el importe, introduce el número de operación y adjunta la imagen de
   evidencia. El estado pasa a `PENDIENTE_VALIDACION`; espera la decisión manual de
   ADMIN para que cambie a `PAGADO` o `RECHAZADO`.
5. En **Mis Reservas**, abre **Mis Inscripciones** para consultar estado, pago y
   comprobante imprimible/guardable como PDF.

### Ver mi perfil

En **Perfil** puedes ver tu nombre, correo, cantidad de reservas realizadas, cantidad
de clases en las que estás inscrito y el monto total gastado.

### Cerrar sesión

Desde el botón **Cerrar sesión** del menú, tu sesión se cierra y vuelves a la pantalla
de login.

## 3. Administrador

Un administrador tiene, además de todo lo del Usuario, acceso al **Panel Admin**
(visible solo para su rol; cualquier otra persona que intente entrar es redirigida).

El panel tiene pestañas para **Canchas**, **Clases**, **Reservas**, **Inscripciones**,
**Pagos Yape** y **Usuarios**.

### Gestionar canchas

- **Agregar cancha:** botón "Agregar cancha", completa nombre, deporte, descripción,
  precio por hora, capacidad, imagen (URL) y estado (Disponible / No disponible).
  Los deportes y los filtros se cargan desde el catálogo del backend.
- **Editar cancha:** botón "Editar" sobre la tarjeta de la cancha, modifica los campos
  y guarda.
- **Eliminar cancha:** botón "Eliminar", pide confirmación antes de borrar.

### Gestionar clases

- **Agregar clase:** botón "Agregar clase", completa nombre, ícono, nivel/edades,
  horario, profesor, precio mensual y cupos disponibles.
  Los niveles/edades se cargan desde el catálogo del backend.
- **Editar / Eliminar clase:** igual que canchas, con confirmación antes de eliminar.

### Gestionar reservas

- La tabla muestra todas las reservas del sistema: usuario, cancha, fecha/hora,
  precio y estado.
- El administrador puede cambiar estados entre `confirmada`, `cancelada` y `completada`.
  La operación solo puede marcarse completada si su pago está validado. La cancelación
  de una operación pendiente cancela también el pago pendiente.

### Gestionar inscripciones y pagos

- **Inscripciones:** consulta cliente, clase, horario/profesor, importe y estado.
  Los estados administrativos son `inscrita`, `cancelada` y `finalizada`; solo se puede
  finalizar con pago validado.
- **Pagos Yape:** revisa las operaciones `PENDIENTE_VALIDACION`, el importe, número de
  operación y evidencia privada. Abre la imagen, compara la información y confirma o
  rechaza manualmente. El sistema registra el administrador y la fecha de decisión y
  bloquea validar dos veces el mismo intento. Si lo rechaza, la reserva/inscripción
  permanece activa y el cliente puede corregir y reenviar la evidencia en el mismo pago;
  no se inserta una segunda fila con la misma reserva o inscripción. El administrador
  puede cancelar la operación aparte si corresponde.
- Una imagen adjunta por sí sola nunca marca un pago como `PAGADO`. Estos comprobantes
  son internos para fines académicos y no son comprobantes electrónicos autorizados.

### Gestionar usuarios

- La tabla permite buscar por DNI, nombre, usuario, correo, perfil o estado.
- **Agregar usuario / Editar:** permite mantener datos, correo, perfil y estado.
  La contraseña se guarda con BCrypt; al editar, dejarla vacía conserva la actual.
- Cambia el estado entre **Activo** e **Inactivo** para dar de baja o reactivar.
  No se eliminan usuarios físicamente y no se puede dar de baja ni cambiar el
  perfil del último administrador activo.

En todos los casos, si una operación falla (por ejemplo, datos inválidos o un
conflicto de negocio), aparece un mensaje explicando el motivo en vez de un error
genérico.

## 4. Mensajes que puedes encontrar

| Situación | Qué significa |
|---|---|
| "Ya tienes una reserva en ese horario" / similar | Ya existe una reserva tuya que se cruza con el horario elegido. |
| "No hay cupos disponibles" | La clase ya alcanzó su capacidad máxima. |
| "Pendiente de validación" | Se envió el número y la imagen, pero el administrador aún no revisa el pago. |
| "Yape todavía no está configurado" | El negocio debe configurar su número/QR oficial; no uses datos de ejemplo. |
| "No se pudo conectar con el servidor" | El backend no respondió; intenta de nuevo en unos segundos. |
| Redirección a Login al hacer clic en "Mis Reservas" o "Perfil" | No has iniciado sesión (o tu sesión expiró). |
