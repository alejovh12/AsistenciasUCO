package co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.jpa.repository;

import co.edu.uco.asistenciasuco.application.exception.business.ConflictException;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.CierrePeriodoCommandPort;
import co.edu.uco.asistenciasuco.infrastructure.observability.correlation.CorrelationIdContext;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * DEUDA-001 P3 (TD-069, HU174): el cierre masivo del periodo se rechaza con {@code RCN_012} (409) cuando, con el motor de alertas
 * activo, el periodo ya termino y hay matriculas activas con perdida por horas sin revision de cancelacion. Contra SQL Server real,
 * con fixture PROPIO (periodo terminado, grupo, docente y tres matriculas con faltas en las tres sesiones, replica del fixture de
 * BD {@code culm001_c_cierre_fixture.sql}) que se elimina al terminar. Sin {@code assume*}: un dato sembrado que falte hace FALLAR la
 * prueba con un mensaje explicito.
 *
 * <p>Se ejecuta en el gate de integracion ({@code mvnw verify -Pintegration}) contra una BD desechable con el esquema de la rama.
 * Efectos esperados del rechazo: el periodo no se marca cerrado y las matriculas siguen activas.</p>
 */
@Tag("integration")
@SpringBootTest
@MockitoBean(types = JwtDecoder.class)
class CierreMasivoRcn012IT {

    private static final String PREFIJO = "IT-TD069-";

    @Autowired
    private CierrePeriodoCommandPort cierre;
    @Autowired
    private JdbcTemplate jdbc;

    private final List<UUID> sesiones = new ArrayList<>();
    private final List<UUID> matriculas = new ArrayList<>();
    private UUID periodo;
    private UUID grupo;
    private UUID docente;
    private UUID usuarioDocente;
    private UUID administrador;
    private int codigoPeriodo;

    @BeforeEach
    void prepararFixture() {
        CorrelationIdContext.set(UUID.randomUUID());
        administrador = uuidDe("SELECT TOP 1 idUsuario FROM dbo.uv_administrador WHERE estaActivoUsuario = 1", "administrador activo");
        final UUID institucion = uuidDe("SELECT TOP 1 id FROM dbo.uv_institucion", "institucion");
        final UUID asignatura = uuidDe("SELECT TOP 1 id FROM dbo.Asignatura", "asignatura");
        final UUID tipoCc = uuidDe("SELECT TOP 1 id FROM dbo.TipoIdentificacion WHERE tipoIdentificacion = 'CC'", "tipo de identificacion CC");
        final UUID estadoActivo = uuidDe("SELECT id FROM dbo.EstadoEstudianteGrupo WHERE codigo = 'A'", "estado de matricula A");
        final UUID razonSjc = uuidDe("SELECT id FROM dbo.RazonCausa WHERE codigo = 'SJC'", "razon SJC");
        final UUID modo = uuidDe("SELECT TOP 1 id FROM dbo.ModoTomaAsistencia WHERE usaCodigoQr = 0", "modo de toma manual");
        final UUID tomaCerrada = uuidDe("SELECT TOP 1 id FROM dbo.EstadoTomaAsistencia WHERE estaAbierta = 0", "estado de toma cerrada");
        final List<UUID> estudiantes = jdbc.query("SELECT TOP 3 estudiante FROM dbo.EstudiantePrograma ORDER BY estudiante",
                (rs, n) -> UUID.fromString(String.valueOf(rs.getObject(1))));
        if (estudiantes.size() < 3) {
            fail("La BD de integracion necesita al menos 3 estudiantes con programa; hay " + estudiantes.size());
        }

        periodo = UUID.randomUUID();
        grupo = UUID.randomUUID();
        docente = UUID.randomUUID();
        usuarioDocente = UUID.randomUUID();
        codigoPeriodo = 800000 + (int) (Math.abs(System.nanoTime()) % 99999);

        jdbc.update("""
                INSERT INTO dbo.Usuario (id, tipoIdIdentificacion, numeroIdentificacion, primerApellido, segundoApellido, primerNombre,
                    segundoNombre, correo, correoConfirmado, estado)
                VALUES (?, ?, ?, N'IT069', N'', N'DocCierre', N'', ?, 1, 1)""",
                usuarioDocente.toString(), tipoCc.toString(), 1960000000L + Math.abs(System.nanoTime() % 9999999),
                PREFIJO + usuarioDocente.toString().substring(0, 8) + "@fixture.invalid");
        jdbc.update("INSERT INTO dbo.Docente (id, usuario) VALUES (?, ?)", docente.toString(), usuarioDocente.toString());
        jdbc.update("""
                INSERT INTO dbo.PeriodoAcademico (id, institucion, nombre, codigo, fechaInicio, fechaFin, anio)
                VALUES (?, ?, ?, ?, DATEADD(DAY, -90, CAST(GETDATE() AS DATE)), DATEADD(DAY, -2, CAST(GETDATE() AS DATE)), YEAR(GETDATE()))""",
                periodo.toString(), institucion.toString(), PREFIJO + "Periodo", codigoPeriodo);
        jdbc.update("""
                INSERT INTO dbo.Grupo (id, asignatura, periodoAcademico, codigo, nombre, cantidadEstudiantes, cantidadEstudiantesFinalizaron,
                    cantidadEstudiantesCancelaronVoluntadPropia, cantidadEstudiantesCancelaronAutomaticamente, docente)
                VALUES (?, ?, ?, ?, ?, 30, 0, 0, 0, ?)""",
                grupo.toString(), asignatura.toString(), periodo.toString(), 300000 + (int) (Math.abs(System.nanoTime()) % 100000),
                PREFIJO + "Grupo", docente.toString());

        for (final UUID estudiante : estudiantes) {
            final UUID matricula = UUID.randomUUID();
            matriculas.add(matricula);
            jdbc.update("INSERT INTO dbo.EstudianteGrupo (id, estado, estudiante, grupo) VALUES (?, ?, ?, ?)",
                    matricula.toString(), estadoActivo.toString(), estudiante.toString(), grupo.toString());
        }

        for (int numero = 1; numero <= 3; numero++) {
            final UUID sesion = UUID.randomUUID();
            final UUID toma = UUID.randomUUID();
            sesiones.add(sesion);
            jdbc.update("""
                    INSERT INTO dbo.Sesion (id, nombre, numero, codigo, numeroSemana, grupo, fechaHoraInicio, fechaHoraFin, procedenciaTemporal)
                    VALUES (?, ?, ?, LEFT(REPLACE(CONVERT(VARCHAR(36), NEWID()), '-', ''), 8), 1, ?,
                        DATEADD(HOUR, -1, DATEADD(DAY, ?, SYSUTCDATETIME())), DATEADD(DAY, ?, SYSUTCDATETIME()), N'UTC_V2')""",
                    sesion.toString(), PREFIJO + "Sesion " + numero, numero, grupo.toString(), -(40 - numero), -(40 - numero));
            jdbc.update("""
                    INSERT INTO dbo.TomaAsistencia (id, sesion, numero, modo, estado, esImplicita, docenteApertura, fechaAperturaUtc,
                        fechaCierreUtc, idCorrelacionApertura)
                    SELECT ?, s.id, 1, ?, ?, 0, ?, CAST(s.fechaHoraInicio AS DATETIME2(0)), CAST(s.fechaHoraFin AS DATETIME2(0)), NEWID()
                    FROM dbo.Sesion s WHERE s.id = ?""",
                    toma.toString(), modo.toString(), tomaCerrada.toString(), docente.toString(), sesion.toString());
            // Dos matriculas con falta sin justa causa en las tres sesiones (100 % por horas); la tercera sin asistencia registrada.
            for (final UUID matricula : matriculas.subList(0, 2)) {
                final UUID asistencia = UUID.randomUUID();
                jdbc.update("INSERT INTO dbo.Asistencia (id, estudianteGrupo, sesion) VALUES (?, ?, ?)",
                        asistencia.toString(), matricula.toString(), sesion.toString());
                jdbc.update("""
                        INSERT INTO dbo.DetalleAsistencia (id, codigo, asistencia, asistio, razonCausa, fechaHoraInicio, fechaHoraFin, toma,
                            registradoPorEstudiante, fechaRegistroUtc)
                        SELECT NEWID(), NEXT VALUE FOR dbo.seq_detalle_asistencia_codigo, ?, 0, ?, s.fechaHoraInicio, s.fechaHoraFin, ?, 0,
                            SYSUTCDATETIME()
                        FROM dbo.Sesion s WHERE s.id = ?""",
                        asistencia.toString(), razonSjc.toString(), toma.toString(), sesion.toString());
            }
        }
    }

    @AfterEach
    void limpiarFixture() {
        try {
            for (final UUID sesion : sesiones) {
                co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.TomaAsistenciaTestSql
                        .limpiarDependientesDeSesion(jdbc, sesion.toString());
                jdbc.update("DELETE FROM dbo.Sesion WHERE id = ?", sesion.toString());
            }
            for (final UUID matricula : matriculas) {
                jdbc.update("DELETE FROM dbo.EstudianteGrupo WHERE id = ?", matricula.toString());
            }
            if (grupo != null) {
                jdbc.update("DELETE FROM dbo.Grupo WHERE id = ?", grupo.toString());
            }
            if (periodo != null) {
                jdbc.update("DELETE FROM dbo.PeriodoAcademico WHERE id = ?", periodo.toString());
            }
            if (docente != null) {
                jdbc.update("DELETE FROM dbo.Docente WHERE id = ?", docente.toString());
            }
            if (usuarioDocente != null) {
                jdbc.update("DELETE FROM dbo.Usuario WHERE id = ?", usuarioDocente.toString());
            }
        } finally {
            sesiones.clear();
            matriculas.clear();
            CorrelationIdContext.clear();
        }
    }

    @Test
    void con_perdidas_por_horas_sin_revision_el_cierre_masivo_responde_rcn_012_y_no_cierra_nada() {
        final ConflictException rechazo = assertThrows(ConflictException.class,
                () -> cierre.ejecutarCierreMasivoPeriodo(String.valueOf(codigoPeriodo), "IT-TD069", administrador));

        assertEquals("RCN_012", rechazo.getCode());
        final Integer activas = jdbc.queryForObject("""
                SELECT COUNT(*) FROM dbo.EstudianteGrupo eg INNER JOIN dbo.EstadoEstudianteGrupo e ON e.id = eg.estado
                WHERE eg.grupo = ? AND e.codigo = 'A'""", Integer.class, grupo.toString());
        assertEquals(3, activas, "El cierre bloqueado no debe cambiar el estado de ninguna matricula.");
        final Integer cerrado = jdbc.queryForObject(
                "SELECT COUNT(*) FROM dbo.PeriodoAcademico WHERE id = ? AND fechaCierreUtc IS NOT NULL", Integer.class, periodo.toString());
        assertEquals(0, cerrado, "Un cierre bloqueado por RCN_012 no marca el periodo como cerrado.");
        final Integer revisiones = jdbc.queryForObject("""
                SELECT COUNT(*) FROM dbo.RevisionCancelacion r INNER JOIN dbo.EstudianteGrupo eg ON eg.id = r.estudianteGrupo
                WHERE eg.grupo = ?""", Integer.class, grupo.toString());
        assertEquals(0, revisiones, "El SP no crea revisiones: solo se bloquea.");
        assertTrue(rechazo.getMessage() == null || !rechazo.getMessage().contains("DBCODE"), "DBCODE es interno y no sale al cliente.");
    }

    private UUID uuidDe(final String sql, final String descripcion) {
        final List<UUID> filas = jdbc.query(sql, (rs, n) -> UUID.fromString(String.valueOf(rs.getObject(1))));
        if (filas.isEmpty()) {
            fail("La BD de integracion no tiene el dato sembrado requerido por el fixture: " + descripcion);
        }
        return filas.getFirst();
    }
}
