package co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.jpa.repository;

import co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.TomaAsistenciaTestSql;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.fail;

/**
 * DEUDA-001 P3 (TD-105): datos academicos propios para las IT de paridad que antes dependian de datos "vivos" y se omitian con
 * {@code assume*}. Crea, con DML marcado con {@value #PREFIJO} y borrado en {@link #eliminar()}, lo minimo que esas pruebas necesitan:
 * dos estudiantes sin programa, dos grupos de la misma asignatura con tres sesiones cada uno (una cancelada), un estudiante matriculado
 * en ambos con asistencia en varias sesiones (y una cabecera sin detalle) y otro con asistencia solo en sesiones ajenas al primero.
 * Los catalogos (asignatura, tipo de identificacion, estados, modos de toma, tipo de cancelacion) los siembra el esquema: si faltan, FALLA.
 */
final class DatosAcademicosFixture {

    static final String PREFIJO = "IT-TD105-";

    private final JdbcTemplate jdbc;
    private final List<UUID> sesiones = new ArrayList<>();
    private final List<UUID> matriculas = new ArrayList<>();
    private final List<UUID> grupos = new ArrayList<>();
    private final List<UUID> estudiantes = new ArrayList<>();
    private final List<UUID> usuarios = new ArrayList<>();
    private UUID periodo;
    private UUID docente;

    DatosAcademicosFixture(final JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    void crear() {
        final UUID institucion = uuidDe("SELECT TOP 1 id FROM dbo.uv_institucion", "institucion");
        final UUID asignatura = uuidDe("SELECT TOP 1 id FROM dbo.Asignatura", "asignatura");
        final UUID tipoCc = uuidDe("SELECT TOP 1 id FROM dbo.TipoIdentificacion WHERE tipoIdentificacion = 'CC'", "tipo de identificacion CC");
        final UUID estadoActivo = uuidDe("SELECT id FROM dbo.EstadoEstudianteGrupo WHERE codigo = 'A'", "estado de matricula A");
        final UUID modo = uuidDe("SELECT TOP 1 id FROM dbo.ModoTomaAsistencia WHERE usaCodigoQr = 0", "modo de toma manual");
        final UUID tomaCerrada = uuidDe("SELECT TOP 1 id FROM dbo.EstadoTomaAsistencia WHERE estaAbierta = 0", "estado de toma cerrada");
        final UUID tipoCancelacion = uuidDe("SELECT TOP 1 id FROM dbo.TipoCancelacionSesion WHERE esAutomatica = 0",
                "tipo de cancelacion manual");
        final UUID administrador = uuidDe("SELECT TOP 1 idUsuario FROM dbo.uv_administrador WHERE estaActivoUsuario = 1", "administrador activo");

        final UUID usuarioDocente = usuario(tipoCc, "Docente");
        docente = UUID.randomUUID();
        jdbc.update("INSERT INTO dbo.Docente (id, usuario) VALUES (?, ?)", docente.toString(), usuarioDocente.toString());
        final UUID estudiante1 = estudiante(tipoCc, "Uno");
        final UUID estudiante2 = estudiante(tipoCc, "Dos");

        periodo = UUID.randomUUID();
        jdbc.update("""
                INSERT INTO dbo.PeriodoAcademico (id, institucion, nombre, codigo, fechaInicio, fechaFin, anio)
                VALUES (?, ?, ?, ?, DATEADD(DAY, -90, CAST(GETDATE() AS DATE)), DATEADD(DAY, 90, CAST(GETDATE() AS DATE)), YEAR(GETDATE()))""",
                periodo.toString(), institucion.toString(), PREFIJO + "Periodo", 700000 + (int) (Math.abs(System.nanoTime()) % 99999));

        final UUID grupoA = grupo(asignatura, "A");
        final UUID grupoB = grupo(asignatura, "B");
        final UUID matricula1A = matricula(estadoActivo, estudiante1, grupoA);
        final UUID matricula1B = matricula(estadoActivo, estudiante1, grupoB);
        final UUID matricula2B = matricula(estadoActivo, estudiante2, grupoB);

        final List<UUID> sesionesA = sesiones(grupoA, modo, tomaCerrada, 1);
        final List<UUID> sesionesB = sesiones(grupoB, modo, tomaCerrada, 4);
        // Estudiante 1: asistencia con detalle en las tres sesiones de A y solo una cabecera SIN detalle en la primera de B.
        for (final UUID sesion : sesionesA) {
            asistenciaConDetalle(matricula1A, sesion);
        }
        jdbc.update("INSERT INTO dbo.Asistencia (id, estudianteGrupo, sesion) VALUES (?, ?, ?)",
                UUID.randomUUID().toString(), matricula1B.toString(), sesionesB.get(0).toString());
        // Estudiante 2: asistencia solo en sesiones de B que el estudiante 1 no tiene.
        asistenciaConDetalle(matricula2B, sesionesB.get(1));
        asistenciaConDetalle(matricula2B, sesionesB.get(2));
        // Una sesion cancelada en cada grupo.
        for (final UUID cancelada : List.of(sesionesA.get(2), sesionesB.get(2))) {
            jdbc.update("""
                    INSERT INTO dbo.SesionCancelacion (sesion, tipoCancelacion, motivo, usuarioEjecutor, idCorrelacion)
                    VALUES (?, ?, ?, ?, NEWID())""",
                    cancelada.toString(), tipoCancelacion.toString(), PREFIJO + "cancelada", administrador.toString());
        }
    }

    void eliminar() {
        for (final UUID sesion : sesiones) {
            TomaAsistenciaTestSql.limpiarDependientesDeSesion(jdbc, sesion.toString());
            jdbc.update("DELETE FROM dbo.Sesion WHERE id = ?", sesion.toString());
        }
        for (final UUID matricula : matriculas) {
            jdbc.update("DELETE FROM dbo.EstudianteGrupo WHERE id = ?", matricula.toString());
        }
        for (final UUID grupo : grupos) {
            jdbc.update("DELETE FROM dbo.Grupo WHERE id = ?", grupo.toString());
        }
        if (periodo != null) {
            jdbc.update("DELETE FROM dbo.PeriodoAcademico WHERE id = ?", periodo.toString());
        }
        if (docente != null) {
            jdbc.update("DELETE FROM dbo.Docente WHERE id = ?", docente.toString());
        }
        for (final UUID estudiante : estudiantes) {
            jdbc.update("DELETE FROM dbo.Estudiante WHERE id = ?", estudiante.toString());
        }
        for (final UUID usuario : usuarios) {
            jdbc.update("DELETE FROM dbo.Usuario WHERE id = ?", usuario.toString());
        }
        sesiones.clear();
        matriculas.clear();
        grupos.clear();
        estudiantes.clear();
        usuarios.clear();
        periodo = null;
        docente = null;
    }

    private UUID usuario(final UUID tipoCc, final String nombre) {
        final UUID id = UUID.randomUUID();
        usuarios.add(id);
        jdbc.update("""
                INSERT INTO dbo.Usuario (id, tipoIdIdentificacion, numeroIdentificacion, primerApellido, segundoApellido, primerNombre,
                    segundoNombre, correo, correoConfirmado, estado)
                VALUES (?, ?, ?, N'IT105', N'', ?, N'', ?, 1, 1)""",
                id.toString(), tipoCc.toString(), 1970000000L + Math.abs(System.nanoTime() % 9999999), nombre,
                PREFIJO + id.toString().substring(0, 8) + "@fixture.invalid");
        return id;
    }

    private UUID estudiante(final UUID tipoCc, final String nombre) {
        final UUID usuario = usuario(tipoCc, "Est" + nombre);
        final UUID id = UUID.randomUUID();
        estudiantes.add(id);
        jdbc.update("INSERT INTO dbo.Estudiante (id, usuario) VALUES (?, ?)", id.toString(), usuario.toString());
        return id;
    }

    private UUID grupo(final UUID asignatura, final String nombre) {
        final UUID id = UUID.randomUUID();
        grupos.add(id);
        jdbc.update("""
                INSERT INTO dbo.Grupo (id, asignatura, periodoAcademico, codigo, nombre, cantidadEstudiantes, cantidadEstudiantesFinalizaron,
                    cantidadEstudiantesCancelaronVoluntadPropia, cantidadEstudiantesCancelaronAutomaticamente, docente)
                VALUES (?, ?, ?, ?, ?, 30, 0, 0, 0, ?)""",
                id.toString(), asignatura.toString(), periodo.toString(), 400000 + (int) (Math.abs(System.nanoTime()) % 100000),
                PREFIJO + "Grupo " + nombre, docente.toString());
        return id;
    }

    private UUID matricula(final UUID estadoActivo, final UUID estudiante, final UUID grupo) {
        final UUID id = UUID.randomUUID();
        matriculas.add(id);
        jdbc.update("INSERT INTO dbo.EstudianteGrupo (id, estado, estudiante, grupo) VALUES (?, ?, ?, ?)",
                id.toString(), estadoActivo.toString(), estudiante.toString(), grupo.toString());
        return id;
    }

    /** Tres sesiones pasadas del grupo, cada una con su toma 1 cerrada. {@code desplazamiento} separa los dias de cada grupo. */
    private List<UUID> sesiones(final UUID grupo, final UUID modo, final UUID tomaCerrada, final int desplazamiento) {
        final List<UUID> creadas = new ArrayList<>();
        for (int numero = 1; numero <= 3; numero++) {
            final UUID sesion = UUID.randomUUID();
            sesiones.add(sesion);
            creadas.add(sesion);
            final int dias = -(10 * desplazamiento + numero);
            jdbc.update("""
                    INSERT INTO dbo.Sesion (id, nombre, numero, codigo, numeroSemana, grupo, fechaHoraInicio, fechaHoraFin, procedenciaTemporal)
                    VALUES (?, ?, ?, LEFT(REPLACE(CONVERT(VARCHAR(36), NEWID()), '-', ''), 8), 1, ?,
                        DATEADD(HOUR, -1, DATEADD(DAY, ?, SYSUTCDATETIME())), DATEADD(DAY, ?, SYSUTCDATETIME()), N'UTC_V2')""",
                    sesion.toString(), PREFIJO + "Sesion " + numero, numero, grupo.toString(), dias, dias);
            jdbc.update("""
                    INSERT INTO dbo.TomaAsistencia (id, sesion, numero, modo, estado, esImplicita, docenteApertura, fechaAperturaUtc,
                        fechaCierreUtc, idCorrelacionApertura)
                    SELECT NEWID(), s.id, 1, ?, ?, 0, ?, CAST(s.fechaHoraInicio AS DATETIME2(0)), CAST(s.fechaHoraFin AS DATETIME2(0)), NEWID()
                    FROM dbo.Sesion s WHERE s.id = ?""",
                    modo.toString(), tomaCerrada.toString(), docente.toString(), sesion.toString());
        }
        return creadas;
    }

    private void asistenciaConDetalle(final UUID matricula, final UUID sesion) {
        final UUID razon = uuidDe("SELECT id FROM dbo.RazonCausa WHERE codigo = 'SJC'", "razon SJC");
        final UUID asistencia = UUID.randomUUID();
        jdbc.update("INSERT INTO dbo.Asistencia (id, estudianteGrupo, sesion) VALUES (?, ?, ?)",
                asistencia.toString(), matricula.toString(), sesion.toString());
        jdbc.update("""
                INSERT INTO dbo.DetalleAsistencia (id, codigo, asistencia, asistio, razonCausa, fechaHoraInicio, fechaHoraFin, toma,
                    registradoPorEstudiante, fechaRegistroUtc)
                SELECT NEWID(), NEXT VALUE FOR dbo.seq_detalle_asistencia_codigo, ?, 0, ?, s.fechaHoraInicio, s.fechaHoraFin,
                    (SELECT t.id FROM dbo.TomaAsistencia t WHERE t.sesion = s.id AND t.numero = 1), 0, SYSUTCDATETIME()
                FROM dbo.Sesion s WHERE s.id = ?""",
                asistencia.toString(), razon.toString(), sesion.toString());
    }

    private UUID uuidDe(final String sql, final String descripcion) {
        final List<UUID> filas = jdbc.query(sql, (rs, n) -> UUID.fromString(String.valueOf(rs.getObject(1))));
        if (filas.isEmpty()) {
            fail("La BD de integracion no tiene el dato sembrado requerido por el fixture: " + descripcion);
        }
        return filas.getFirst();
    }
}
