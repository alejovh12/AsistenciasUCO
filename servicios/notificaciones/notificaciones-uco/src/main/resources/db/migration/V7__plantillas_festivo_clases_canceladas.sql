-- E2E P3 (Ola 4 F-09): la recarga de festivos cancela las sesiones de los dias festivos recien cargados. El docente titular y los estudiantes activos
-- reciben UN correo con el resumen de sus clases canceladas ese festivo (igual que el receso academico, pero con el festivo como causa).
-- V1 a V6 ya estan aplicadas: no se editan.

INSERT INTO dbo.TipoNotificacion (tipo, descripcion, interno) VALUES
    ('FESTIVO_CLASES_CANCELADAS_DOCENTE', N'Día festivo: resumen al docente titular de sus clases canceladas por la carga de festivos.', 0),
    ('FESTIVO_CLASES_CANCELADAS_ESTUDIANTE', N'Día festivo: resumen al estudiante de las clases canceladas por la carga de festivos.', 0);

INSERT INTO dbo.TipoNotificacionMarcador (id, tipo, marcador, descripcion, ejemplo, obligatorio) VALUES
    (NEWID(), 'FESTIVO_CLASES_CANCELADAS_DOCENTE', 'docente', N'Nombre completo del docente titular', N'María Rostagno', 1),
    (NEWID(), 'FESTIVO_CLASES_CANCELADAS_DOCENTE', 'motivo', N'Motivo de la cancelación (el día festivo)', N'Festivo: Día del Trabajo', 1),
    (NEWID(), 'FESTIVO_CLASES_CANCELADAS_DOCENTE', 'clases', N'Clases canceladas del docente (asignatura, grupo y fecha), separadas por punto y coma', N'Ingeniería de Software, G01 de Ingeniería de Software, 01/05/2027 08:00 a 10:00', 1),
    (NEWID(), 'FESTIVO_CLASES_CANCELADAS_ESTUDIANTE', 'estudiante', N'Nombre completo del estudiante', N'Juan Pérez', 1),
    (NEWID(), 'FESTIVO_CLASES_CANCELADAS_ESTUDIANTE', 'motivo', N'Motivo de la cancelación (el día festivo)', N'Festivo: Día del Trabajo', 1),
    (NEWID(), 'FESTIVO_CLASES_CANCELADAS_ESTUDIANTE', 'clases', N'Clases canceladas del estudiante (asignatura, grupo y fecha), separadas por punto y coma', N'Ingeniería de Software, G01 de Ingeniería de Software, 01/05/2027 08:00 a 10:00', 1);

INSERT INTO dbo.PlantillaNotificacion (id, tipo, idioma, version, asunto, cuerpo, activa, creadoPor, creadoEn) VALUES
    (NEWID(), 'FESTIVO_CLASES_CANCELADAS_DOCENTE', 'es', 1, N'Clases canceladas por día festivo', N'Hola {docente}. {motivo}. Estas clases suyas quedaron canceladas y no requieren toma de asistencia: {clases}.', 1, N'sistema', SYSDATETIMEOFFSET()),
    (NEWID(), 'FESTIVO_CLASES_CANCELADAS_ESTUDIANTE', 'es', 1, N'Clases canceladas por día festivo', N'Hola {estudiante}. {motivo}. Estas clases quedaron canceladas y no cuentan como inasistencia: {clases}.', 1, N'sistema', SYSDATETIMEOFFSET());
