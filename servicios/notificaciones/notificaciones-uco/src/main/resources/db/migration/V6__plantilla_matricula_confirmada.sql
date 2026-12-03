-- E2E 2026-12-02 (H-52): el estudiante que se matricula con el token o el PIN del docente recibe un correo de matricula confirmada con la
-- asignatura, el grupo, el docente titular y el periodo. Solo sale con una matricula nueva (repetir el PIN no envia nada). V1 a V5 ya estan aplicadas: no se editan.

INSERT INTO dbo.TipoNotificacion (tipo, descripcion, interno) VALUES
    ('MATRICULA_CONFIRMADA_ESTUDIANTE', N'Matrícula confirmada: aviso al estudiante que se matriculó con el token o el PIN del docente, con la asignatura, el grupo, el docente y el periodo.', 0);

INSERT INTO dbo.TipoNotificacionMarcador (id, tipo, marcador, descripcion, ejemplo, obligatorio) VALUES
    (NEWID(), 'MATRICULA_CONFIRMADA_ESTUDIANTE', 'estudiante', N'Nombre completo del estudiante', N'Juan Pérez', 1),
    (NEWID(), 'MATRICULA_CONFIRMADA_ESTUDIANTE', 'asignatura', N'Nombre de la asignatura', N'Ingeniería de Software', 1),
    (NEWID(), 'MATRICULA_CONFIRMADA_ESTUDIANTE', 'grupo', N'Nombre del grupo', N'G01', 1),
    (NEWID(), 'MATRICULA_CONFIRMADA_ESTUDIANTE', 'docente', N'Nombre completo del docente titular', N'María Rostagno', 1),
    (NEWID(), 'MATRICULA_CONFIRMADA_ESTUDIANTE', 'periodo', N'Nombre del periodo académico', N'2026-2', 1);

INSERT INTO dbo.PlantillaNotificacion (id, tipo, idioma, version, asunto, cuerpo, activa, creadoPor, creadoEn) VALUES
    (NEWID(), 'MATRICULA_CONFIRMADA_ESTUDIANTE', 'es', 1, N'Matrícula confirmada: {asignatura}', N'Hola {estudiante}. Su matrícula quedó confirmada en la plataforma de asistencia de la Universidad Católica de Oriente. Asignatura: {asignatura}. Grupo: {grupo}. Docente: {docente}. Periodo: {periodo}.', 1, N'sistema', SYSDATETIMEOFFSET());
