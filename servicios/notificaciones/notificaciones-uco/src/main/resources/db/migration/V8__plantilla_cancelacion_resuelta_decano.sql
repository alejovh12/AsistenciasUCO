-- A1 Reglas (decisión 6): el coordinador resuelve una cancelación por inasistencia al 20 % y el decano de la facultad del grupo recibe un correo
-- informativo (el decano no resuelve en estos casos). Una sola plantilla cubre la aprobación y el rechazo con {resolucion}.
-- V1 a V7 ya estan aplicadas: no se editan.

INSERT INTO dbo.TipoNotificacion (tipo, descripcion, interno) VALUES
    ('CANCELACION_RESUELTA_DECANO', N'Cancelación por inasistencia resuelta por el coordinador: aviso informativo al decano de la facultad del grupo.', 0);

INSERT INTO dbo.TipoNotificacionMarcador (id, tipo, marcador, descripcion, ejemplo, obligatorio) VALUES
    (NEWID(), 'CANCELACION_RESUELTA_DECANO', 'decano', N'Nombre completo del decano que recibe el correo', N'Luis Ramírez', 1),
    (NEWID(), 'CANCELACION_RESUELTA_DECANO', 'estudiante', N'Nombre completo del estudiante', N'Juan Pérez', 1),
    (NEWID(), 'CANCELACION_RESUELTA_DECANO', 'grupo', N'Nombre del grupo y asignatura', N'G01 de Ingeniería de Software', 1),
    (NEWID(), 'CANCELACION_RESUELTA_DECANO', 'docente', N'Nombre completo del docente titular', N'María Rostagno', 1),
    (NEWID(), 'CANCELACION_RESUELTA_DECANO', 'resolucion', N'Resultado de la resolución (aprobó o rechazó)', N'aprobó', 1),
    (NEWID(), 'CANCELACION_RESUELTA_DECANO', 'porcentaje', N'Porcentaje de inasistencia acumulado', N'21.5', 1),
    (NEWID(), 'CANCELACION_RESUELTA_DECANO', 'motivo', N'Motivo de la resolución', N'Pérdida por inasistencia', 1),
    (NEWID(), 'CANCELACION_RESUELTA_DECANO', 'resolutor', N'Nombre completo de quien resolvió', N'Ana Gómez', 1);

INSERT INTO dbo.PlantillaNotificacion (id, tipo, idioma, version, asunto, cuerpo, activa, creadoPor, creadoEn) VALUES
    (NEWID(), 'CANCELACION_RESUELTA_DECANO', 'es', 1, N'Cancelación por inasistencia resuelta en {grupo}', N'Hola {decano}. {resolutor} {resolucion} la cancelación por inasistencia de {estudiante} en {grupo} (docente {docente}; {porcentaje}% de inasistencia). Motivo: {motivo}. Este aviso es informativo.', 1, N'sistema', SYSDATETIMEOFFSET());
