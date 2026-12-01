package co.edu.uco.asistenciasuco.application.features;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;

import co.edu.uco.asistenciasuco.application.features.admin.admitirestudiante.primaryports.dto.AdmisionEstudianteDTO;
import co.edu.uco.asistenciasuco.application.features.docente.consultarasignaturas.primaryports.dto.AsignaturaDocenteDTO;
import co.edu.uco.asistenciasuco.application.features.docente.consultarasignaturas.usecase.domain.AsignaturaDocenteDomain;
import co.edu.uco.asistenciasuco.application.features.sesion.common.EstadoHorarioSesion;
import co.edu.uco.asistenciasuco.application.features.sesion.common.dto.SesionV2ConsultadaDTO;
import co.edu.uco.asistenciasuco.application.features.sesion.common.entity.SesionProcedenciaEntity;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.projection.AsignaturaDocenteProjection;
import java.time.LocalDateTime;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/**
 * E2E paquete G (H-46, H-53, H-56): los constructores anteriores a los campos nuevos los dejan en su valor neutro
 * (sin nombre del docente, sin etiqueta del estado de cuenta, sesion sin asistencia).
 */
class CamposNuevosE2eGCompatibilidadTest {

    private static final UUID ID = UUID.randomUUID();
    private static final LocalDateTime INICIO = LocalDateTime.of(2027, 2, 1, 13, 0);
    private static final LocalDateTime FIN = INICIO.plusHours(2);

    @Test
    void admision_sin_etiqueta_deja_nombreEstadoCuenta_nulo() {
        final AdmisionEstudianteDTO dto = new AdmisionEstudianteDTO(ID, ID, true, "ACTIVA", false);
        assertEquals("ACTIVA", dto.estadoCuenta());
        assertNull(dto.nombreEstadoCuenta());
    }

    @Test
    void asignatura_docente_sin_nombre_del_docente_lo_deja_nulo() {
        final AsignaturaDocenteDTO dto10 = new AsignaturaDocenteDTO(ID, "A", ID, "G", ID, "P", ID, "T", 3, 30);
        final AsignaturaDocenteDTO dto9 = new AsignaturaDocenteDTO(ID, "A", ID, "G", ID, "P", ID, "T", 3);
        final AsignaturaDocenteDomain dom10 = new AsignaturaDocenteDomain(ID, "A", ID, "G", ID, "P", ID, "T", 3, 30);
        final AsignaturaDocenteDomain dom9 = new AsignaturaDocenteDomain(ID, "A", ID, "G", ID, "P", ID, "T", 3);
        final AsignaturaDocenteProjection pro10 = new AsignaturaDocenteProjection(ID, "A", ID, "G", ID, "P", ID, "T", 3, 30);
        final AsignaturaDocenteProjection pro9 = new AsignaturaDocenteProjection(ID, "A", ID, "G", ID, "P", ID, "T", 3);

        assertNull(dto10.nombreDocente());
        assertEquals(30, dto10.capacidadMaximaPermitida());
        assertNull(dto9.nombreDocente());
        assertNull(dto9.capacidadMaximaPermitida());
        assertNull(dom10.nombreDocente());
        assertEquals(30, dom10.capacidadMaximaPermitida());
        assertNull(dom9.nombreDocente());
        assertNull(pro10.nombreDocente());
        assertEquals(30, pro10.capacidadMaximaPermitida());
        assertNull(pro9.nombreDocente());
    }

    @Test
    void sesion_consultada_sin_bandera_no_tiene_asistencia() {
        final SesionV2ConsultadaDTO conSolicitud = new SesionV2ConsultadaDTO(ID, ID, "S", 1, "SES-01", 1, "G1", "Grupo",
                INICIO, FIN, "CONFIRMADA", "CONFIRMADA", null, "APROBADA", false);
        final SesionV2ConsultadaDTO conCancelacion = new SesionV2ConsultadaDTO(ID, ID, "S", 1, "SES-01", 1, "G1", "Grupo",
                INICIO, FIN, "CONFIRMADA", "CONFIRMADA", null);
        final SesionV2ConsultadaDTO programada = new SesionV2ConsultadaDTO(ID, ID, "S", 1, "SES-01", 1, "G1", "Grupo",
                INICIO, FIN, "CONFIRMADA", "CONFIRMADA");

        assertEquals("APROBADA", conSolicitud.estadoSolicitud());
        assertFalse(conSolicitud.tieneAsistencia());
        assertFalse(conCancelacion.tieneAsistencia());
        assertFalse(programada.tieneAsistencia());
    }

    @Test
    void sesion_procedencia_sin_bandera_no_tiene_asistencia() {
        final SesionProcedenciaEntity conSolicitud = new SesionProcedenciaEntity(ID, ID, "S", 1, "SES-01", 1, "G1", "Grupo",
                INICIO, FIN, EstadoHorarioSesion.CONFIRMADA, "CONFIRMADA", null, "APROBADA", false);
        final SesionProcedenciaEntity conCancelacion = new SesionProcedenciaEntity(ID, ID, "S", 1, "SES-01", 1, "G1", "Grupo",
                INICIO, FIN, EstadoHorarioSesion.CONFIRMADA, "CONFIRMADA", null);

        assertEquals("APROBADA", conSolicitud.estadoSolicitud());
        assertFalse(conSolicitud.tieneAsistencia());
        assertFalse(conCancelacion.tieneAsistencia());
    }
}
