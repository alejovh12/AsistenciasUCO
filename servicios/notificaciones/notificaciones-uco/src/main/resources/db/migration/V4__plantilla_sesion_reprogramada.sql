-- E2E 2026-11-30, paquete B (H-23): el docente cambio la fecha u hora de una sesion programada; aviso a cada estudiante activo del grupo
-- con el horario anterior y el nuevo. V1..V3 ya estan aplicadas: no se editan.

INSERT INTO dbo.TipoNotificacion (tipo, descripcion, interno) VALUES
    ('SESION_REPROGRAMADA', N'Clase reprogramada por el docente titular: aviso a cada estudiante activo del grupo con el horario anterior y el nuevo.', 0);

INSERT INTO dbo.TipoNotificacionMarcador (id, tipo, marcador, descripcion, ejemplo, obligatorio) VALUES
    (NEWID(), 'SESION_REPROGRAMADA', 'estudiante', N'Nombre completo del estudiante (o saludo colectivo)', N'Juan Pérez', 1),
    (NEWID(), 'SESION_REPROGRAMADA', 'asignatura', N'Nombre de la asignatura', N'Ingeniería de Software', 1),
    (NEWID(), 'SESION_REPROGRAMADA', 'grupo', N'Nombre del grupo y asignatura', N'G01 de Ingeniería de Software', 1),
    (NEWID(), 'SESION_REPROGRAMADA', 'fechaAnterior', N'Fecha anterior de la sesión (hora institucional)', N'09/12/2026', 1),
    (NEWID(), 'SESION_REPROGRAMADA', 'horaInicioAnterior', N'Hora de inicio anterior (hora institucional)', N'11:00', 1),
    (NEWID(), 'SESION_REPROGRAMADA', 'horaFinAnterior', N'Hora de fin anterior (hora institucional)', N'13:00', 1),
    (NEWID(), 'SESION_REPROGRAMADA', 'fecha', N'Nueva fecha de la sesión (hora institucional)', N'09/12/2026', 1),
    (NEWID(), 'SESION_REPROGRAMADA', 'horaInicio', N'Nueva hora de inicio (hora institucional)', N'08:00', 1),
    (NEWID(), 'SESION_REPROGRAMADA', 'horaFin', N'Nueva hora de fin (hora institucional)', N'10:00', 1),
    (NEWID(), 'SESION_REPROGRAMADA', 'docente', N'Nombre completo del docente titular', N'María Rostagno', 1);

INSERT INTO dbo.PlantillaNotificacion (id, tipo, idioma, version, asunto, cuerpo, activa, creadoPor, creadoEn) VALUES
    (NEWID(), 'SESION_REPROGRAMADA', 'es', 1, N'Clase reprogramada: {asignatura} ({fecha})', N'Hola {estudiante}. El docente {docente} reprogramó la clase de {asignatura} del grupo {grupo}. Antes: {fechaAnterior} de {horaInicioAnterior} a {horaFinAnterior}. Ahora: {fecha} de {horaInicio} a {horaFin}.', 1, N'sistema', SYSDATETIMEOFFSET());
