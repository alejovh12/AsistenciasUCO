-- E2E-C (H-40): plantilla del aviso al titular de una cuenta que ya existe cuando alguien intenta registrarse por QR con su documento o su correo.
-- El backend responde igual exista o no la cuenta (anti-enumeracion) y este correo es el unico aviso real; se envia solo al correo registrado del
-- titular, nunca al escrito en el formulario, y no lleva datos del solicitante. V1 a V4 ya estan aplicadas: no se editan.

INSERT INTO dbo.TipoNotificacion (tipo, descripcion, interno) VALUES
    ('REGISTRO_CUENTA_EXISTENTE', N'Registro por QR con una cuenta que ya existe: aviso al titular de la cuenta, con cómo ingresar o recuperar su contraseña.', 0);

INSERT INTO dbo.TipoNotificacionMarcador (id, tipo, marcador, descripcion, ejemplo, obligatorio) VALUES
    (NEWID(), 'REGISTRO_CUENTA_EXISTENTE', 'enlace', N'Enlace de la plataforma de asistencia (o su nombre si no hay URL configurada)', N'https://asistencia.uco.edu.co', 1);

INSERT INTO dbo.PlantillaNotificacion (id, tipo, idioma, version, asunto, cuerpo, activa, creadoPor, creadoEn) VALUES
    (NEWID(), 'REGISTRO_CUENTA_EXISTENTE', 'es', 1, N'Ya tiene una cuenta en la plataforma de asistencia', N'Hola. Alguien intentó registrarse por código QR en la plataforma de asistencia de la Universidad Católica de Oriente con su documento o su correo, pero usted ya tiene una cuenta. Para continuar ingrese a {enlace} con su cuenta; si olvidó su contraseña, use la opción de recuperación de contraseña de la pantalla de inicio de sesión. Si usted no hizo esta solicitud, no tiene que hacer nada: su cuenta no fue modificada.', 1, N'sistema', SYSDATETIMEOFFSET());
