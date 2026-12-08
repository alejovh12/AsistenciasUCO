package co.edu.uco.asistenciasuco.application.features.tomaasistencia;

import co.edu.uco.asistenciasuco.application.exception.business.ForbiddenException;
import co.edu.uco.asistenciasuco.application.exception.validation.ValidationException;
import co.edu.uco.asistenciasuco.application.features.alertainasistencia.common.EvaluadorAlertasInasistencia;
import co.edu.uco.asistenciasuco.application.features.asistencia.common.PaginaResultado;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.common.AsistenciasTomaFiltradas;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.common.ConteosToma;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.common.FiltrosConsultaToma;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.common.RegistroSesionFila;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.common.ResumenTomasSesionPaginadaFila;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.common.SesionTitularAcceso;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.common.TomaAsistenciaAcceso;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.common.TomaAsistenciaEventos;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.consultarasistenciastomafiltradas.primaryports.ConsultarAsistenciasTomaFiltradasInputPort;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.consultarasistenciastomafiltradas.usecase.impl.ConsultarAsistenciasTomaFiltradasUseCaseImpl;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.consultarregistrossesion.primaryports.ConsultarRegistrosSesionInputPort;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.consultarregistrossesion.usecase.impl.ConsultarRegistrosSesionUseCaseImpl;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.consultarresumensesionpaginado.primaryports.ConsultarResumenTomasSesionPaginadoInputPort;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.consultarresumensesionpaginado.usecase.impl.ConsultarResumenTomasSesionPaginadoUseCaseImpl;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.marcarasistenciastomamasivo.primaryports.MarcarAsistenciasTomaMasivoInputPort;
import co.edu.uco.asistenciasuco.application.features.tomaasistencia.marcarasistenciastomamasivo.usecase.impl.MarcarAsistenciasTomaMasivoUseCaseImpl;
import co.edu.uco.asistenciasuco.application.secondaryports.realtime.RealtimeEvent;
import co.edu.uco.asistenciasuco.application.secondaryports.realtime.RealtimePublisherPort;
import co.edu.uco.asistenciasuco.application.secondaryports.repository.SesionProcedenciaQueryPort;
import co.edu.uco.asistenciasuco.application.secondaryports.repository.TomaAsistenciaRepositoryPort;
import co.edu.uco.asistenciasuco.application.secondaryports.repository.projection.SesionProcedenciaRepositoryProjection;
import co.edu.uco.asistenciasuco.application.secondaryports.security.InstitutionalScopePort;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** PAG-SERVIDOR lote 6: casos de uso de la toma filtrada, la accion masiva, el resumen paginado y el detalle de la sesion. */
class TomaPaginadaLote6UseCasesTest {

    private static final UUID USUARIO = UUID.fromString("11111111-0000-0000-0000-000000000001");
    private static final UUID SESION = UUID.fromString("22222222-0000-0000-0000-000000000002");
    private static final UUID GRUPO = UUID.fromString("33333333-0000-0000-0000-000000000003");
    private static final UUID TOMA = UUID.fromString("44444444-0000-0000-0000-000000000004");

    private InstitutionalScopePort scope;
    private SesionProcedenciaQueryPort sesiones;
    private TomaAsistenciaRepositoryPort repositorio;
    private RealtimePublisherPort realtime;
    private EvaluadorAlertasInasistencia evaluador;
    private TomaAsistenciaAcceso acceso;
    private SesionTitularAcceso sesionTitular;

    @BeforeEach
    void preparar() {
        scope = mock(InstitutionalScopePort.class);
        sesiones = mock(SesionProcedenciaQueryPort.class);
        repositorio = mock(TomaAsistenciaRepositoryPort.class);
        realtime = mock(RealtimePublisherPort.class);
        evaluador = mock(EvaluadorAlertasInasistencia.class);
        acceso = new TomaAsistenciaAcceso(repositorio, scope);
        sesionTitular = new SesionTitularAcceso(sesiones, scope);
        when(scope.canDocenteAccessGrupo(USUARIO, GRUPO)).thenReturn(true);
        when(repositorio.consultarToma(TOMA)).thenReturn(Optional.of(TomaAsistenciaUseCasesTest.toma("ABIERTA", 0)));
        when(sesiones.consultarSesion(SESION)).thenReturn(Optional.of(new SesionProcedenciaRepositoryProjection(SESION, GRUPO, "S1", 1,
                "SES-01", 1, "G1", "Grupo 1", LocalDateTime.of(2026, 11, 7, 13, 0), LocalDateTime.of(2026, 11, 7, 15, 0), "UTC_V2", null)));
    }

    @Test
    void toma_filtrada_normaliza_estado_y_busqueda_y_aplica_la_paginacion_por_defecto() {
        final AsistenciasTomaFiltradas esperado = new AsistenciasTomaFiltradas(new PaginaResultado<>(List.of(), 1, 50, 0), null);
        when(repositorio.consultarAsistenciasFiltradas(TOMA, "POR_VALIDAR", "ana", 1, 50, USUARIO)).thenReturn(esperado);

        final AsistenciasTomaFiltradas resultado = new ConsultarAsistenciasTomaFiltradasUseCaseImpl(acceso, repositorio)
                .execute(new ConsultarAsistenciasTomaFiltradasInputPort.Consulta(TOMA, " por_validar ", "  ana ", null, null, USUARIO));

        assertSame(esperado, resultado);
        assertEquals(ConteosToma.VACIOS, resultado.conteos());
        when(repositorio.consultarAsistenciasFiltradas(TOMA, null, null, 2, 15, USUARIO)).thenReturn(esperado);
        assertSame(esperado, new ConsultarAsistenciasTomaFiltradasUseCaseImpl(acceso, repositorio)
                .execute(new ConsultarAsistenciasTomaFiltradasInputPort.Consulta(TOMA, " ", "", 2, 15, USUARIO)));
    }

    @Test
    void toma_filtrada_rechaza_estado_desconocido_busqueda_larga_y_toma_ajena_sin_consultar() {
        final ConsultarAsistenciasTomaFiltradasUseCaseImpl useCase = new ConsultarAsistenciasTomaFiltradasUseCaseImpl(acceso, repositorio);
        final var otro = new ConsultarAsistenciasTomaFiltradasInputPort.Consulta(TOMA, "OTRO", null, 1, 15, USUARIO);
        assertThrows(ValidationException.class, () -> useCase.execute(otro));
        final var larga = new ConsultarAsistenciasTomaFiltradasInputPort.Consulta(TOMA, null, "x".repeat(101), 1, 15, USUARIO);
        assertThrows(ValidationException.class, () -> useCase.execute(larga));
        when(scope.canDocenteAccessGrupo(USUARIO, GRUPO)).thenReturn(false);
        final var ajena = new ConsultarAsistenciasTomaFiltradasInputPort.Consulta(TOMA, "AN", null, 1, 15, USUARIO);
        assertThrows(ForbiddenException.class, () -> useCase.execute(ajena));
        verify(repositorio, never()).consultarAsistenciasFiltradas(any(), any(), any(), anyInt(), anyInt(), any());
        assertThrows(NullPointerException.class, () -> useCase.execute(null));
    }

    @Test
    void accion_masiva_con_cambios_publica_y_evalua_alertas() {
        when(repositorio.marcarMasivo(TOMA, "PRESENTES", USUARIO)).thenReturn(new TomaAsistenciaRepositoryPort.LoteRegistrado(TOMA, SESION, GRUPO, 7));

        final MarcarAsistenciasTomaMasivoInputPort.Resultado resultado = new MarcarAsistenciasTomaMasivoUseCaseImpl(acceso, repositorio,
                new TomaAsistenciaEventos(realtime), evaluador).execute(new MarcarAsistenciasTomaMasivoInputPort.Comando(TOMA, " presentes ", USUARIO));

        assertEquals(new MarcarAsistenciasTomaMasivoInputPort.Resultado(TOMA, SESION, 7), resultado);
        final ArgumentCaptor<RealtimeEvent> captor = ArgumentCaptor.forClass(RealtimeEvent.class);
        verify(realtime).publish(captor.capture());
        assertEquals("ASISTENCIAS_TOMA_ACTUALIZADAS", captor.getValue().type());
        assertEquals(Map.of("grupo", GRUPO.toString(), "sesion", SESION.toString(), "toma", TOMA.toString(), "totalRegistros", 7),
                captor.getValue().payload());
        verify(evaluador).evaluarYAvisar(GRUPO, null);
    }

    @Test
    void accion_masiva_sin_cambios_no_publica_y_rechaza_accion_invalida_sin_escribir() {
        when(repositorio.marcarMasivo(TOMA, "FALTANTES", USUARIO)).thenReturn(new TomaAsistenciaRepositoryPort.LoteRegistrado(TOMA, SESION, GRUPO, 0));
        final MarcarAsistenciasTomaMasivoUseCaseImpl useCase = new MarcarAsistenciasTomaMasivoUseCaseImpl(acceso, repositorio,
                new TomaAsistenciaEventos(realtime), evaluador);

        assertEquals(0, useCase.execute(new MarcarAsistenciasTomaMasivoInputPort.Comando(TOMA, "FALTANTES", USUARIO)).totalRegistros());
        verifyNoInteractions(realtime, evaluador);

        final var todos = new MarcarAsistenciasTomaMasivoInputPort.Comando(TOMA, "TODOS", USUARIO);
        assertThrows(ValidationException.class, () -> useCase.execute(todos));
        final var nula = new MarcarAsistenciasTomaMasivoInputPort.Comando(TOMA, null, USUARIO);
        assertThrows(ValidationException.class, () -> useCase.execute(nula));
        verify(repositorio, never()).marcarMasivo(TOMA, "TODOS", USUARIO);
        assertThrows(NullPointerException.class, () -> useCase.execute(null));
        assertThrows(NullPointerException.class, () -> new MarcarAsistenciasTomaMasivoUseCaseImpl(acceso, repositorio,
                new TomaAsistenciaEventos(realtime), null));
    }

    @Test
    void resumen_paginado_y_detalle_de_la_sesion_exigen_titular_y_normalizan_la_busqueda() {
        final PaginaResultado<ResumenTomasSesionPaginadaFila> resumen = new PaginaResultado<>(List.of(), 1, 50, 0);
        when(repositorio.consultarResumenTomasSesionPaginado(SESION, "ana", 1, 50, USUARIO)).thenReturn(resumen);
        assertSame(resumen, new ConsultarResumenTomasSesionPaginadoUseCaseImpl(sesionTitular, repositorio)
                .execute(new ConsultarResumenTomasSesionPaginadoInputPort.Consulta(SESION, " ana ", null, null, USUARIO)));

        final PaginaResultado<RegistroSesionFila> registros = new PaginaResultado<>(List.of(), 3, 15, 0);
        when(repositorio.consultarRegistrosSesion(SESION, null, 3, 15, USUARIO)).thenReturn(registros);
        assertSame(registros, new ConsultarRegistrosSesionUseCaseImpl(sesionTitular, repositorio)
                .execute(new ConsultarRegistrosSesionInputPort.Consulta(SESION, null, 3, 15, USUARIO)));

        when(scope.canDocenteAccessGrupo(USUARIO, GRUPO)).thenReturn(false);
        final var ajenaResumen = new ConsultarResumenTomasSesionPaginadoInputPort.Consulta(SESION, null, 1, 10, USUARIO);
        assertThrows(ForbiddenException.class, () -> new ConsultarResumenTomasSesionPaginadoUseCaseImpl(sesionTitular, repositorio)
                .execute(ajenaResumen));
        final var ajenaRegistros = new ConsultarRegistrosSesionInputPort.Consulta(SESION, null, 1, 10, USUARIO);
        assertThrows(ForbiddenException.class, () -> new ConsultarRegistrosSesionUseCaseImpl(sesionTitular, repositorio).execute(ajenaRegistros));
        verify(repositorio, never()).consultarRegistrosSesion(any(), anyString(), anyInt(), anyInt(), any());
    }

    @Test
    void filtros_normalizan_y_rechazan() {
        assertNull(FiltrosConsultaToma.estado(null));
        assertEquals("SIN", FiltrosConsultaToma.estado("sin"));
        assertNull(FiltrosConsultaToma.busqueda("   "));
        assertEquals("FALTANTES", FiltrosConsultaToma.accionMasiva(" faltantes"));
        assertThrows(ValidationException.class, () -> FiltrosConsultaToma.accionMasiva(""));
    }
}
