# Fase 1: estabilizacion de usuarios

## Orden de despliegue de la migracion

La aplicacion conserva `spring.jpa.hibernate.ddl-auto=none`. Hibernate no crea
ni altera las tablas; la migracion se aplica manualmente y una sola vez.

1. Hacer y verificar un respaldo de `sportcourt_clase`.
2. Confirmar que el esquema objetivo tiene las cinco tablas base y que las
   columnas/indices de esta migracion aun no existen. El script no es idempotente
   para el `ALTER TABLE`; no volver a ejecutarlo si ya se aplico.
3. Revisar que el usuario de migracion tenga permiso para alterar `usuarios`
   y crear `codigo_verificacion`.
4. Ejecutar `backend/src/main/resources/sql/migrate_tercer_avance_usuarios.sql`
   una sola vez sobre la base `sportcourt_clase`.
5. Verificar `SHOW CREATE TABLE usuarios`, `SHOW CREATE TABLE codigo_verificacion`,
   los indices unicos y que todas las cuentas existentes tengan `estado='ACTIVO'`.
6. Completar `dni`, `nombres`, `apellidos` y `usuario` de cuentas antiguas desde
   una fuente validada. No se puede separar el nombre antiguo con seguridad ni
   deducir DNI/usuario del correo. La migracion deja esos campos NULL y mantiene
   el acceso por email mientras se completa esta informacion.
7. Desplegar el backend y frontend de esta fase. Las nuevas altas requieren DNI,
   nombres, apellidos y usuario; las contrasenas siguen en BCrypt.

La columna antigua `nombre`, el email, la contrasena, `rol` y las claves
foraneas de reservas/inscripciones se conservan. La migracion no reescribe los
roles antes del despliegue: el backend nuevo traduce los valores antiguos
`usuario`/`admin` a `CLIENTE`/`ADMIN` y escribe los valores canonicos para
cuentas nuevas y editadas.

No se deben imponer `NOT NULL` en los nuevos campos de identidad hasta que se
hayan completado y auditado todas las filas existentes. Este paso requiere una
migracion posterior, una vez que no queden valores NULL ni duplicados.