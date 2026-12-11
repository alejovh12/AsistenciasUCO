package co.edu.uco.asistenciasuco.application.features.coordinador.vinculardocenteprograma.usecase.impl;

import co.edu.uco.asistenciasuco.application.exception.business.ConflictException;
import co.edu.uco.asistenciasuco.application.exception.business.ForbiddenException;
import co.edu.uco.asistenciasuco.application.exception.internal.InternalApplicationException;
import co.edu.uco.asistenciasuco.application.features.coordinador.common.domain.DocenteProgramaDomain;
import co.edu.uco.asistenciasuco.application.features.coordinador.vinculardocenteprograma.usecase.domain.VincularDocenteProgramaDomain;
import co.edu.uco.asistenciasuco.application.features.docente.exception.DocenteErrorCode;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.DocenteProgramaCommandPort;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.DocenteProgramaQueryPort;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.command.VincularDocenteProgramaCommand;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.projection.DocenteProgramaProjection;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.projection.DocentesProgramaFiltro;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.projection.DocentesProgramaPagina;
import co.edu.uco.asistenciasuco.application.secondaryports.identity.IdentityProviderPort;
import co.edu.uco.asistenciasuco.application.secondaryports.identity.dto.CrearCuentaIdentidadDTO;
import co.edu.uco.asistenciasuco.application.secondaryports.identity.dto.CuentaIdentidadDTO;
import co.edu.uco.asistenciasuco.application.secondaryports.repository.UsuarioRepositoryPort;
import co.edu.uco.asistenciasuco.application.secondaryports.repository.projection.UsuarioIdentidadRepositoryProjection;
import co.edu.uco.asistenciasuco.application.secondaryports.security.InstitutionalScopePort;
import co.edu.uco.asistenciasuco.application.features.identidad.activacioncuenta.ActivacionCuentaService;
import co.edu.uco.asistenciasuco.application.security.InstitutionalRole;
import co.edu.uco.asistenciasuco.crosscutting.exception.CrosscuttingException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** HU091: vinculacion de docente al programa con aprovisionamiento IAM posterior al commit en DB. */
class VincularDocenteProgramaUseCaseImplTest {

    private static final UUID ACTOR = UUID.randomUUID();
    private static final UUID PROGRAMA = UUID.randomUUID();
    private static final UUID TIPO_ID = UUID.randomUUID();
    private static final UUID ID_USUARIO = UUID.randomUUID();
    private static final UUID ID_DOCENTE = UUID.randomUUID();
    private static final String CORREO = "jorge.henao@uco.edu.co";

    private final InstitutionalScopePort scopePort = mock(InstitutionalScopePort.class);
    private final DocenteProgramaCommandPort commandPort = mock(DocenteProgramaCommandPort.class);
    private final DocenteProgramaQueryPort queryPort = mock(DocenteProgramaQueryPort.class);
    private final UsuarioRepositoryPort usuarioRepositoryPort = mock(UsuarioRepositoryPort.class);
    private final ActivacionCuentaService activacion = mock(ActivacionCuentaService.class);
    private final IdentityProviderPort identityProviderPort = mock(IdentityProviderPort.class);
    private final co.edu.uco.asistenciasuco.application.secondaryports.identity.UsuarioSincronizacionIdentidadPort desfases = mock(co.edu.uco.asistenciasuco.application.secondaryports.identity.UsuarioSincronizacionIdentidadPort.class);
    private VincularDocenteProgramaUseCaseImpl useCase;

    @BeforeEach
    void preparar() {
        useCase = new VincularDocenteProgramaUseCaseImpl(scopePort, commandPort, queryPort,
                usuarioRepositoryPort, activacion, identityProviderPort, desfases);
        when(scopePort.findProgramaIdByCoordinadorUsuario(ACTOR)).thenReturn(Optional.of(PROGRAMA));
        when(identityProviderPort.crearCuenta(any())).thenReturn(new CuentaIdentidadDTO("kc-1", true));
    }

    @Test
    void constructor_rechaza_dependencias_nulas() {
        assertThrows(NullPointerException.class, () -> new VincularDocenteProgramaUseCaseImpl(null, commandPort,
                queryPort, usuarioRepositoryPort, activacion, identityProviderPort));
        assertThrows(NullPointerException.class, () -> new VincularDocenteProgramaUseCaseImpl(scopePort, null,
                queryPort, usuarioRepositoryPort, activacion, identityProviderPort));
        assertThrows(NullPointerException.class, () -> new VincularDocenteProgramaUseCaseImpl(scopePort, commandPort,
                null, usuarioRepositoryPort, activacion, identityProviderPort));
        assertThrows(NullPointerException.class, () -> new VincularDocenteProgramaUseCaseImpl(scopePort, commandPort,
                queryPort, null, activacion, identityProviderPort));
        assertThrows(NullPointerException.class, () -> new VincularDocenteProgramaUseCaseImpl(scopePort, commandPort,
                queryPort, usuarioRepositoryPort, null, identityProviderPort));
        assertThrows(NullPointerException.class, () -> new VincularDocenteProgramaUseCaseImpl(scopePort, commandPort,
                queryPort, usuarioRepositoryPort, activacion, null));
    }

    @Test
    void execute_rechaza_dominio_nulo() {
        assertThrows(CrosscuttingException.class, () -> useCase.execute(null));
    }

    @Test
    void T_091_08_sin_programa_del_coordinador_lanza_forbidden_y_no_toca_db_ni_iam() {
        final UUID otro = UUID.randomUUID();
        when(scopePort.findProgramaIdByCoordinadorUsuario(otro)).thenReturn(Optional.empty());

        final var dominioNuevo = dominioNuevo(otro);
        assertThrows(ForbiddenException.class, () -> useCase.execute(dominioNuevo));

        verifyNoInteractions(commandPort, identityProviderPort, activacion);
    }

    @Test
    void T_091_01_modo_nuevo_sin_contrasena_persiste_secreto_inutilizable_cuenta_pendiente_y_aviso_de_activacion() {
        when(usuarioRepositoryPort.consultarUsuarioPorCorreo(CORREO))
                .thenReturn(Optional.empty())
                .thenReturn(Optional.of(usuario()));
        when(queryPort.consultar(eq(ACTOR), any())).thenReturn(pagina(fila()));

        final DocenteProgramaDomain resultado = useCase.execute(dominioNuevo(ACTOR));

        final ArgumentCaptor<VincularDocenteProgramaCommand> comando = ArgumentCaptor.forClass(VincularDocenteProgramaCommand.class);
        verify(commandPort).vincular(comando.capture());
        assertNull(comando.getValue().idDocente());
        assertEquals(PROGRAMA, comando.getValue().idPrograma());
        assertEquals("1017555444", comando.getValue().numeroIdentificacion());
        assertEquals(ACTOR, comando.getValue().usuarioEjecutor());

        final ArgumentCaptor<CrearCuentaIdentidadDTO> cuenta = ArgumentCaptor.forClass(CrearCuentaIdentidadDTO.class);
        verify(identityProviderPort).crearCuenta(cuenta.capture());
        assertEquals(ID_USUARIO, cuenta.getValue().idUsuario());
        assertEquals("1017555444", cuenta.getValue().username());
        assertEquals(CORREO, cuenta.getValue().correo());
        // IDENT-002: la cuenta nace sin credencial y pendiente; el docente define la clave al activarla.
        assertNull(cuenta.getValue().passwordInicial());
        assertTrue(cuenta.getValue().requiereVerificacionCorreo());
        assertEquals(InstitutionalRole.DOCENTE, cuenta.getValue().rolInstitucional());
        assertEquals(ID_DOCENTE, resultado.idDocente());
        verify(activacion).avisar(ID_USUARIO, "Jorge", InstitutionalRole.DOCENTE);
    }

    @Test
    void IDENT002_cuenta_ya_existente_en_el_proveedor_no_recibe_aviso_de_activacion() {
        when(queryPort.consultar(eq(ACTOR), any())).thenReturn(pagina(fila()));
        when(identityProviderPort.crearCuenta(any())).thenReturn(new CuentaIdentidadDTO("kc-1", false));

        useCase.execute(dominioDocente(ID_DOCENTE));

        verify(activacion, never()).avisar(any(), any(), any());
    }

    @Test
    void T_091_02_modo_docente_existente_no_envia_hash_y_aprovisiona_sin_password() {
        when(queryPort.consultar(eq(ACTOR), any())).thenReturn(pagina(fila()));

        final DocenteProgramaDomain resultado = useCase.execute(dominioDocente(ID_DOCENTE));

        final ArgumentCaptor<VincularDocenteProgramaCommand> comando = ArgumentCaptor.forClass(VincularDocenteProgramaCommand.class);
        verify(commandPort).vincular(comando.capture());
        assertEquals(ID_DOCENTE, comando.getValue().idDocente());

        final ArgumentCaptor<DocentesProgramaFiltro> filtro = ArgumentCaptor.forClass(DocentesProgramaFiltro.class);
        verify(queryPort).consultar(eq(ACTOR), filtro.capture());
        assertEquals(PROGRAMA, filtro.getValue().idPrograma());
        assertEquals(ID_DOCENTE, filtro.getValue().idDocente());

        final ArgumentCaptor<CrearCuentaIdentidadDTO> cuenta = ArgumentCaptor.forClass(CrearCuentaIdentidadDTO.class);
        verify(identityProviderPort).crearCuenta(cuenta.capture());
        assertNull(cuenta.getValue().passwordInicial());
        assertEquals(InstitutionalRole.DOCENTE, cuenta.getValue().rolInstitucional());
        assertEquals(ID_DOCENTE, resultado.idDocente());
    }

    @Test
    void T_091_03_modo_usuario_existente_relee_por_id_de_usuario() {
        when(queryPort.consultar(eq(ACTOR), any())).thenReturn(pagina(fila()));

        useCase.execute(new VincularDocenteProgramaDomain(ACTOR, null, ID_USUARIO, null, null, null, null, null, null,
                null));

        final ArgumentCaptor<VincularDocenteProgramaCommand> comando = ArgumentCaptor.forClass(VincularDocenteProgramaCommand.class);
        verify(commandPort).vincular(comando.capture());
        assertEquals(ID_USUARIO, comando.getValue().idUsuario());
        final ArgumentCaptor<DocentesProgramaFiltro> filtro = ArgumentCaptor.forClass(DocentesProgramaFiltro.class);
        verify(queryPort).consultar(eq(ACTOR), filtro.capture());
        assertEquals(ID_USUARIO, filtro.getValue().idUsuario());
        verify(identityProviderPort).crearCuenta(any());
    }

    @Test
    void T_091_16_N2_falla_de_keycloak_tras_el_commit_conserva_el_vinculo_y_deja_la_cuenta_pendiente_de_sincronizacion() {
        when(queryPort.consultar(eq(ACTOR), any())).thenReturn(pagina(fila()));
        when(identityProviderPort.crearCuenta(any())).thenThrow(new IdentityProviderPort.IdentityProviderException("kc caido"));

        final var dominioDocente2 = dominioDocente(ID_DOCENTE);
        final var resultado = useCase.execute(dominioDocente2);

        assertNotNull(resultado);
        verify(commandPort, times(1)).vincular(any());
        verify(desfases).registrar(eq(ID_USUARIO), eq("APROVISIONAR"), any());
        verify(activacion, never()).avisar(any(), any(), any());
    }

    @Test
    void T_091_16b_conflicto_de_identidad_en_keycloak_es_409_con_unicidad_de_correo() {
        when(queryPort.consultar(eq(ACTOR), any())).thenReturn(pagina(fila()));
        when(identityProviderPort.crearCuenta(any())).thenThrow(IdentityProviderPort.IdentityProviderException.conflicto("usuario huerfano"));

        final var dominioDocente2 = dominioDocente(ID_DOCENTE);
        final var error = assertThrows(co.edu.uco.asistenciasuco.application.exception.business.ConflictException.class,
                () -> useCase.execute(dominioDocente2));

        assertEquals("ERR_UNICIDAD_CORREO", error.getCode());
        verify(commandPort, times(1)).vincular(any());
    }

    @Test
    void T_091_17_reintento_tras_fallo_iam_con_misma_persona_ya_vinculada_solo_reintenta_el_aprovisionamiento() {
        when(usuarioRepositoryPort.consultarUsuarioPorCorreo(CORREO)).thenReturn(Optional.of(usuario()));
        when(queryPort.consultar(eq(ACTOR), any())).thenReturn(pagina(fila()));

        final DocenteProgramaDomain resultado = useCase.execute(dominioNuevo(ACTOR));

        verify(commandPort, never()).vincular(any());
        final ArgumentCaptor<CrearCuentaIdentidadDTO> cuenta = ArgumentCaptor.forClass(CrearCuentaIdentidadDTO.class);
        verify(identityProviderPort).crearCuenta(cuenta.capture());
        assertNull(cuenta.getValue().passwordInicial());
        assertEquals(ID_DOCENTE, resultado.idDocente());
    }

    @Test
    void F2A_DEF_001_mismo_correo_y_vinculo_con_documento_distinto_es_conflicto_sin_mutaciones_ni_iam() {
        when(usuarioRepositoryPort.consultarUsuarioPorCorreo(CORREO)).thenReturn(Optional.of(usuario()));
        when(queryPort.consultar(eq(ACTOR), any())).thenReturn(pagina(fila()));
        final VincularDocenteProgramaDomain solicitud = new VincularDocenteProgramaDomain(
                ACTOR, null, null, TIPO_ID, "1017555445", "Jorge", null, "Henao", null,
                CORREO);

        final ConflictException error = assertThrows(ConflictException.class, () -> useCase.execute(solicitud));

        assertEquals(DocenteErrorCode.ERR_PERSONA_YA_REGISTRADA.code(), error.getCode());
        verifyNoInteractions(commandPort, identityProviderPort);
    }

    @Test
    void persona_existente_con_el_mismo_correo_pero_sin_vinculo_en_el_programa_delega_en_la_db_que_responde_DOC_003() {
        when(usuarioRepositoryPort.consultarUsuarioPorCorreo(CORREO)).thenReturn(Optional.of(usuario()));
        when(queryPort.consultar(eq(ACTOR), any())).thenReturn(new DocentesProgramaPagina(List.of(), 0))
                .thenReturn(pagina(fila()));

        useCase.execute(dominioNuevo(ACTOR));

        verify(commandPort).vincular(any());
    }

    @Test
    void fila_no_encontrada_despues_del_comando_es_error_interno() {
        when(queryPort.consultar(eq(ACTOR), any())).thenReturn(new DocentesProgramaPagina(List.of(), 0));

        final var dominioDocente = dominioDocente(ID_DOCENTE);
        assertThrows(InternalApplicationException.class, () -> useCase.execute(dominioDocente));

        verifyNoInteractions(identityProviderPort);
    }

    private static VincularDocenteProgramaDomain dominioNuevo(final UUID actor) {
        return new VincularDocenteProgramaDomain(actor, null, null, TIPO_ID, "1017555444", "Jorge", null, "Henao", null,
                CORREO);
    }

    private static VincularDocenteProgramaDomain dominioDocente(final UUID idDocente) {
        return new VincularDocenteProgramaDomain(ACTOR, idDocente, null, null, null, null, null, null, null,
                null);
    }

    private static UsuarioIdentidadRepositoryProjection usuario() {
        return new UsuarioIdentidadRepositoryProjection(ID_USUARIO, TIPO_ID, "1017555444", "Jorge", "Henao", CORREO);
    }

    private static DocenteProgramaProjection fila() {
        return new DocenteProgramaProjection(UUID.randomUUID(), ID_DOCENTE, ID_USUARIO, "CC", "1017555444", "Jorge", null,
                "Henao", null, "Jorge Henao", CORREO,
                Instant.parse("2026-10-22T10:00:00Z"), 0, true);
    }

    private static DocentesProgramaPagina pagina(final DocenteProgramaProjection fila) {
        return new DocentesProgramaPagina(List.of(fila), 1);
    }
}
