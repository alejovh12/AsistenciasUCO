package co.edu.uco.asistenciasuco.application.features.catalogo;

import co.edu.uco.asistenciasuco.application.features.catalogo.sincronizarmensajes.primaryports.SincronizarMensajesCatalogoInputPort.AvisoCambioMensaje;
import co.edu.uco.asistenciasuco.application.features.catalogo.sincronizarmensajes.usecase.impl.SincronizarMensajesCatalogoUseCaseImpl;
import co.edu.uco.asistenciasuco.application.features.catalogo.sincronizarparametros.primaryports.SincronizarParametrosCatalogoInputPort.AvisoCambioParametro;
import co.edu.uco.asistenciasuco.application.features.catalogo.sincronizarparametros.usecase.impl.SincronizarParametrosCatalogoUseCaseImpl;
import co.edu.uco.asistenciasuco.application.secondaryports.audit.SincronizacionExternaAuditPort;
import co.edu.uco.asistenciasuco.application.secondaryports.audit.SincronizacionExternaAuditPort.Origen;
import co.edu.uco.asistenciasuco.application.secondaryports.audit.SincronizacionExternaAuditPort.RegistroSincronizacion;
import co.edu.uco.asistenciasuco.application.secondaryports.catalog.CatalogInvalidationPort;
import co.edu.uco.asistenciasuco.application.secondaryports.catalog.MessageCatalogSourcePort;
import co.edu.uco.asistenciasuco.application.secondaryports.catalog.MessageCatalogSourcePort.MensajeExterno;
import co.edu.uco.asistenciasuco.application.secondaryports.catalog.ParameterCatalogSourcePort;
import co.edu.uco.asistenciasuco.application.secondaryports.catalog.ParameterCatalogSourcePort.ParametroExterno;
import co.edu.uco.asistenciasuco.application.secondaryports.realtime.RealtimePublisherPort;
import co.edu.uco.asistenciasuco.application.secondaryports.repository.MensajeCatalogoRepositoryPort;
import co.edu.uco.asistenciasuco.application.secondaryports.repository.ParametroCatalogoRepositoryPort;
import co.edu.uco.asistenciasuco.application.secondaryports.repository.ParametroCatalogoRepositoryPort.ResultadoSincronizacion;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** H-06 / HU172: los cambios del Catalogo de Parametros y de MessageUcoLab quedan en la auditoria de la aplicacion. */
class SincronizacionExternaAuditoriaTest {

    private static final Instant AHORA = Instant.parse("2026-11-30T12:00:00Z");

    private final SincronizacionExternaAuditPort auditoria = mock(SincronizacionExternaAuditPort.class);

    // ---------------------------------------------------------------- parametros

    private final ParameterCatalogSourcePort fuenteP = mock(ParameterCatalogSourcePort.class);
    private final ParametroCatalogoRepositoryPort repoP = mock(ParametroCatalogoRepositoryPort.class);
    private final SincronizarParametrosCatalogoUseCaseImpl parametros = new SincronizarParametrosCatalogoUseCaseImpl(
            fuenteP, repoP, mock(CatalogInvalidationPort.class), ".", null, null, Clock.fixed(AHORA, ZoneOffset.UTC),
            mock(co.edu.uco.asistenciasuco.application.secondaryports.catalog.ParameterValueRetentionPort.class), auditoria);

    private static AvisoCambioParametro avisoP(final String id, final String tipo, final String nombre) {
        return new AvisoCambioParametro(id, tipo, nombre, null, null, AHORA);
    }

    private RegistroSincronizacion unicoRegistro() {
        final ArgumentCaptor<RegistroSincronizacion> captor = ArgumentCaptor.forClass(RegistroSincronizacion.class);
        verify(auditoria).registrar(captor.capture());
        return captor.getValue();
    }

    @Test
    void parametro_aplicado_audita_valor_anterior_y_nuevo() {
        when(fuenteP.obtener("MATRICULA_QR.HABILITADA")).thenReturn(Optional.of(new ParametroExterno("MATRICULA_QR", "HABILITADA", "false")));
        when(repoP.obtenerValor("MATRICULA_QR", "HABILITADA")).thenReturn(Optional.of("true"));
        when(repoP.sincronizarParametroExterno(anyString(), anyString(), any(), any(), any(), any())).thenReturn(ResultadoSincronizacion.APLICADO);

        parametros.procesarAviso(avisoP("e1", "MetadataUpdated", "MATRICULA_QR.HABILITADA"));

        final RegistroSincronizacion r = unicoRegistro();
        assertEquals(Origen.CATALOGO_PARAMETROS, r.origen());
        assertEquals("SINCRONIZAR_PARAMETRO_EXTERNO", r.accion());
        assertEquals("MATRICULA_QR.HABILITADA", r.recurso());
        assertEquals("true", r.valorAnterior());
        assertEquals("false", r.valorNuevo());
        assertTrue(r.exitoso());
        assertEquals("e1", r.idEvento());
        assertEquals("MetadataUpdated", r.tipoEvento());
    }

    @Test
    void parametro_rechazado_se_audita_como_fallo() {
        when(fuenteP.obtener("G.K")).thenReturn(Optional.of(new ParametroExterno("G", "K", "abc")));
        when(repoP.obtenerValor("G", "K")).thenReturn(Optional.of("5"));
        when(repoP.sincronizarParametroExterno(anyString(), anyString(), any(), any(), any(), any())).thenReturn(ResultadoSincronizacion.RECHAZADO);

        parametros.procesarAviso(avisoP("e2", "ParameterUpdated", "G.K"));

        final RegistroSincronizacion r = unicoRegistro();
        assertFalse(r.exitoso());
        assertEquals("RECHAZADO", r.motivo());
        assertEquals("5", r.valorAnterior());
        assertEquals("abc", r.valorNuevo());
    }

    @Test
    void parametro_sin_cambios_no_se_audita() {
        when(fuenteP.obtener("G.K")).thenReturn(Optional.of(new ParametroExterno("G", "K", "5")));
        when(repoP.obtenerValor("G", "K")).thenReturn(Optional.of("5"));
        when(repoP.sincronizarParametroExterno(anyString(), anyString(), any(), any(), any(), any())).thenReturn(ResultadoSincronizacion.SIN_CAMBIOS);

        parametros.procesarAviso(avisoP("e3", "ParameterUpdated", "G.K"));

        verify(auditoria, never()).registrar(any());
    }

    @Test
    void parametro_borrado_audita_el_valor_anterior_y_el_regreso_al_defecto() {
        when(fuenteP.obtener("G.K")).thenReturn(Optional.empty());
        when(repoP.obtenerValor("G", "K")).thenReturn(Optional.of("7"));
        when(repoP.sincronizarParametroExterno(anyString(), anyString(), any(), any(), any(), any())).thenReturn(ResultadoSincronizacion.APLICADO);

        parametros.procesarAviso(avisoP("e4", "ParameterDeleted", "G.K"));

        final RegistroSincronizacion r = unicoRegistro();
        assertTrue(r.exitoso());
        assertEquals("7", r.valorAnterior());
        assertNull(r.valorNuevo());
    }

    @Test
    void evento_de_tipo_desconocido_o_sin_nombre_se_audita_como_fallo_ignorado() {
        parametros.procesarAviso(avisoP("e5", "AlgoRaro", "G.K"));
        parametros.procesarAviso(avisoP("e6", "ParameterUpdated", "sin-separador"));

        final ArgumentCaptor<RegistroSincronizacion> captor = ArgumentCaptor.forClass(RegistroSincronizacion.class);
        verify(auditoria, org.mockito.Mockito.times(2)).registrar(captor.capture());
        assertEquals("TIPO_DESCONOCIDO", captor.getAllValues().get(0).motivo());
        assertEquals("NOMBRE_INVALIDO", captor.getAllValues().get(1).motivo());
        assertTrue(captor.getAllValues().stream().noneMatch(RegistroSincronizacion::exitoso));
    }

    @Test
    void reconciliacion_audita_solo_lo_que_cambio() {
        when(fuenteP.listar()).thenReturn(List.of(new ParametroExterno("G", "A", "1"), new ParametroExterno("G", "B", "2")));
        when(repoP.obtenerValor("G", "A")).thenReturn(Optional.of("0"));
        when(repoP.sincronizarParametroExterno(anyString(), anyString(), any(), any(), any(), any()))
                .thenReturn(ResultadoSincronizacion.APLICADO, ResultadoSincronizacion.SIN_CAMBIOS);

        parametros.reconciliarTodo();

        final RegistroSincronizacion r = unicoRegistro();
        assertEquals("G.A", r.recurso());
        assertEquals("RECONCILIACION", r.tipoEvento());
        assertNull(r.idEvento());
    }

    // ---------------------------------------------------------------- mensajes

    private final MessageCatalogSourcePort fuenteM = mock(MessageCatalogSourcePort.class);
    private final MensajeCatalogoRepositoryPort repoM = mock(MensajeCatalogoRepositoryPort.class);
    private final SincronizarMensajesCatalogoUseCaseImpl mensajes = new SincronizarMensajesCatalogoUseCaseImpl(
            fuenteM, repoM, mock(CatalogInvalidationPort.class), mock(RealtimePublisherPort.class), auditoria);

    @Test
    void mensaje_actualizado_se_audita_con_el_texto_nuevo() {
        when(fuenteM.obtener("MSG_VAL001")).thenReturn(Optional.of(new MensajeExterno("VAL_001", "Texto nuevo")));
        when(repoM.sincronizarMensajeUsuario("VAL_001", "Texto nuevo"))
                .thenReturn(MensajeCatalogoRepositoryPort.ResultadoSincronizacion.ACTUALIZADO);

        mensajes.procesarAviso(new AvisoCambioMensaje("m1", "MessageUpdated", "MSG_VAL001"));

        final RegistroSincronizacion r = unicoRegistro();
        assertEquals(Origen.MESSAGEUCOLAB, r.origen());
        assertEquals("SINCRONIZAR_MENSAJE_EXTERNO", r.accion());
        assertEquals("VAL_001", r.recurso());
        assertEquals("Texto nuevo", r.valorNuevo());
        assertTrue(r.exitoso());
    }

    @Test
    void mensaje_que_la_bd_no_tiene_se_audita_en_un_aviso_pero_no_en_la_reconciliacion() {
        when(fuenteM.obtener("UI_X")).thenReturn(Optional.of(new MensajeExterno("UI_X", "Hola")));
        when(fuenteM.listar()).thenReturn(List.of(new MensajeExterno("UI_X", "Hola")));
        when(repoM.sincronizarMensajeUsuario("UI_X", "Hola")).thenReturn(MensajeCatalogoRepositoryPort.ResultadoSincronizacion.NO_EXISTE);

        mensajes.reconciliarTodo();
        verify(auditoria, never()).registrar(any());

        mensajes.procesarAviso(new AvisoCambioMensaje("m2", "MessageCreated", "UI_X"));
        assertEquals("SIN_FILA_EN_BD", unicoRegistro().motivo());
    }

    @Test
    void mensaje_borrado_y_aviso_de_tipo_desconocido_se_auditan() {
        mensajes.procesarAviso(new AvisoCambioMensaje("m3", "MessageDeleted", "VAL_001"));
        mensajes.procesarAviso(new AvisoCambioMensaje("m4", "Otro", "VAL_001"));

        final ArgumentCaptor<RegistroSincronizacion> captor = ArgumentCaptor.forClass(RegistroSincronizacion.class);
        verify(auditoria, org.mockito.Mockito.times(2)).registrar(captor.capture());
        assertEquals("BORRADO_SOLO_CACHE", captor.getAllValues().get(0).motivo());
        assertTrue(captor.getAllValues().get(0).exitoso());
        assertEquals("TIPO_DESCONOCIDO", captor.getAllValues().get(1).motivo());
        assertFalse(captor.getAllValues().get(1).exitoso());
    }
}
