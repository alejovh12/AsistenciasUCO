package co.edu.uco.asistenciasuco.application.features.matriculaqr;

import co.edu.uco.asistenciasuco.application.exception.business.ConflictException;
import co.edu.uco.asistenciasuco.application.exception.business.ForbiddenException;
import co.edu.uco.asistenciasuco.application.exception.business.ResourceNotFoundException;
import co.edu.uco.asistenciasuco.application.exception.business.TooManyRequestsException;
import co.edu.uco.asistenciasuco.application.features.matriculaqr.exception.MatriculaQrErrorCode;
import co.edu.uco.asistenciasuco.application.features.matriculaqr.primaryports.MatricularEstudianteAutenticadoInputPort;
import co.edu.uco.asistenciasuco.application.features.matriculaqr.primaryports.ValidarTokenMatriculaInputPort;
import co.edu.uco.asistenciasuco.application.secondaryports.catalog.ParameterCatalogPort;
import co.edu.uco.asistenciasuco.application.secondaryports.security.BloqueoIntentosFallidosPort;
import co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.security.VentanaDeslizanteBloqueoIntentosAdapter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * E2E-C (H-41): bloqueo del estudiante autenticado tras 5 codigos de matricula invalidos en 15 minutos (parametros
 * {@code MATRICULA_QR/PIN_MAX_FALLOS} y {@code PIN_VENTANA_MINUTOS}). Solo cuentan los codigos invalidos (MQR_001); los aciertos y
 * los demas rechazos no. Se prueba con el contador real en memoria y un reloj controlado.
 */
class MatriculaQrIntentosPolicyTest {

    private static final UUID USUARIO = UUID.fromString("22222222-2222-2222-2222-222222222222");
    private static final UUID OTRO = UUID.fromString("33333333-3333-3333-3333-333333333333");

    private final AtomicReference<Instant> ahora = new AtomicReference<>(Instant.parse("2026-12-01T10:00:00Z"));
    private final Clock reloj = new Clock() {
        @Override
        public java.time.ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(final java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return ahora.get();
        }
    };

    private ParameterCatalogPort parametros;
    private MatriculaQrIntentosPolicy policy;

    @BeforeEach
    void preparar() {
        parametros = mock(ParameterCatalogPort.class);
        when(parametros.getParameter("MATRICULA_QR", "PIN_MAX_FALLOS")).thenReturn(Optional.of("5"));
        when(parametros.getParameter("MATRICULA_QR", "PIN_VENTANA_MINUTOS")).thenReturn(Optional.of("15"));
        policy = new MatriculaQrIntentosPolicy(parametros, new VentanaDeslizanteBloqueoIntentosAdapter(100, reloj));
    }

    private static String fallo() {
        throw new ResourceNotFoundException(MatriculaQrErrorCode.MQR_001);
    }

    private void fallar(final UUID usuario, final int veces) {
        for (int i = 0; i < veces; i++) {
            assertThrows(ResourceNotFoundException.class, () -> policy.ejecutar(usuario, MatriculaQrIntentosPolicyTest::fallo));
        }
    }

    @Test
    void los_cinco_primeros_fallos_responden_el_error_del_codigo_y_el_sexto_intento_se_bloquea_con_429() {
        fallar(USUARIO, 5);

        final TooManyRequestsException bloqueo = assertThrows(TooManyRequestsException.class,
                () -> policy.ejecutar(USUARIO, () -> "no debe ejecutarse"));

        assertEquals("MQR_010", bloqueo.getCode());
        assertEquals(15 * 60L, bloqueo.retryAfterSegundos());
        assertEquals(java.util.List.of("15 minutos"), bloqueo.getMessageArgs());
        assertTrue(bloqueo.getMessage().contains("15 minutos"), bloqueo.getMessage());
    }

    @Test
    void un_acierto_no_cuenta_como_fallo_ni_reinicia_los_anteriores() {
        fallar(USUARIO, 4);
        assertEquals("ok", policy.ejecutar(USUARIO, () -> "ok"));
        assertEquals("ok", policy.ejecutar(USUARIO, () -> "ok"));

        fallar(USUARIO, 1);

        assertThrows(TooManyRequestsException.class, () -> policy.ejecutar(USUARIO, () -> "ok"));
    }

    @Test
    void con_el_usuario_bloqueado_un_codigo_correcto_tambien_se_rechaza() {
        fallar(USUARIO, 5);
        final AtomicInteger llamadas = new AtomicInteger();

        assertThrows(TooManyRequestsException.class, () -> policy.ejecutar(USUARIO, llamadas::incrementAndGet));

        assertEquals(0, llamadas.get());
    }

    @Test
    void el_bloqueo_es_por_usuario() {
        fallar(USUARIO, 5);

        assertEquals("ok", policy.ejecutar(OTRO, () -> "ok"));
    }

    @Test
    void la_espera_baja_con_el_tiempo_y_el_bloqueo_termina_cuando_el_fallo_mas_antiguo_sale_de_la_ventana() {
        fallar(USUARIO, 1);
        ahora.set(ahora.get().plusSeconds(60));
        fallar(USUARIO, 4);

        ahora.set(ahora.get().plusSeconds(30));
        final TooManyRequestsException bloqueo = assertThrows(TooManyRequestsException.class, () -> policy.ejecutar(USUARIO, () -> "ok"));
        // el primer fallo ocurrio hace 90 s: faltan 900 - 90 = 810 s (13,5 min -> 14 minutos)
        assertEquals(810L, bloqueo.retryAfterSegundos());
        assertEquals(java.util.List.of("14 minutos"), bloqueo.getMessageArgs());

        ahora.set(ahora.get().plusSeconds(810));
        assertEquals("ok", policy.ejecutar(USUARIO, () -> "ok"));
    }

    @Test
    void los_intentos_rechazados_por_el_bloqueo_no_extienden_la_espera() {
        fallar(USUARIO, 5);
        for (int i = 0; i < 10; i++) {
            assertThrows(TooManyRequestsException.class, () -> policy.ejecutar(USUARIO, () -> "ok"));
        }

        ahora.set(ahora.get().plus(Duration.ofMinutes(15)));

        assertEquals("ok", policy.ejecutar(USUARIO, () -> "ok"));
    }

    @Test
    void solo_el_codigo_invalido_mqr_001_cuenta_otros_rechazos_de_negocio_no() {
        for (int i = 0; i < 20; i++) {
            assertThrows(ConflictException.class, () -> policy.ejecutar(USUARIO, () -> {
                throw new ConflictException(MatriculaQrErrorCode.MQR_004);
            }));
            assertThrows(ForbiddenException.class, () -> policy.ejecutar(USUARIO, () -> {
                throw new ForbiddenException(MatriculaQrErrorCode.MQR_002);
            }));
        }

        assertEquals("ok", policy.ejecutar(USUARIO, () -> "ok"));
    }

    @Test
    void los_dos_valores_se_leen_del_catalogo_en_cada_peticion() {
        when(parametros.getParameter("MATRICULA_QR", "PIN_MAX_FALLOS")).thenReturn(Optional.of("2"));
        when(parametros.getParameter("MATRICULA_QR", "PIN_VENTANA_MINUTOS")).thenReturn(Optional.of("1"));
        fallar(USUARIO, 2);

        final TooManyRequestsException bloqueo = assertThrows(TooManyRequestsException.class, () -> policy.ejecutar(USUARIO, () -> "ok"));

        assertEquals(60L, bloqueo.retryAfterSegundos());
        assertEquals(java.util.List.of("1 minuto"), bloqueo.getMessageArgs());
    }

    @Test
    void con_un_catalogo_caido_o_un_valor_invalido_rigen_los_valores_por_defecto_5_y_15() {
        when(parametros.getParameter("MATRICULA_QR", "PIN_MAX_FALLOS")).thenThrow(new ParameterCatalogPort.ParameterCatalogException("caido", null));
        when(parametros.getParameter("MATRICULA_QR", "PIN_VENTANA_MINUTOS")).thenReturn(Optional.of("abc"));
        fallar(USUARIO, MatriculaQrIntentosPolicy.MAX_FALLOS_POR_DEFECTO);

        final TooManyRequestsException bloqueo = assertThrows(TooManyRequestsException.class, () -> policy.ejecutar(USUARIO, () -> "ok"));

        assertEquals(MatriculaQrIntentosPolicy.VENTANA_MINUTOS_POR_DEFECTO * 60L, bloqueo.retryAfterSegundos());
    }

    @Test
    void el_texto_de_la_espera_usa_segundos_por_debajo_de_un_minuto_y_minutos_hacia_arriba() {
        assertEquals("1 segundo", MatriculaQrIntentosPolicy.textoEspera(1));
        assertEquals("45 segundos", MatriculaQrIntentosPolicy.textoEspera(45));
        assertEquals("1 minuto", MatriculaQrIntentosPolicy.textoEspera(60));
        assertEquals("2 minutos", MatriculaQrIntentosPolicy.textoEspera(61));
        assertEquals("15 minutos", MatriculaQrIntentosPolicy.textoEspera(900));
    }

    @Test
    void el_usuario_y_las_dependencias_son_obligatorios() {
        assertThrows(NullPointerException.class, () -> policy.ejecutar(null, () -> "ok"));
        assertThrows(NullPointerException.class, () -> new MatriculaQrIntentosPolicy(null, mock(BloqueoIntentosFallidosPort.class)));
        assertThrows(NullPointerException.class, () -> new MatriculaQrIntentosPolicy(parametros, null));
    }

    // ---------------------------------------------------------------- envoltorios de los puertos de entrada

    @Test
    void validar_con_usuario_autenticado_se_bloquea_tras_cinco_codigos_invalidos_sin_llamar_al_caso_de_uso() {
        final ValidarTokenMatriculaInputPort delegado = mock(ValidarTokenMatriculaInputPort.class);
        when(delegado.execute(any())).thenThrow(new ResourceNotFoundException(MatriculaQrErrorCode.MQR_001));
        final var puerto = MatriculaQrConBloqueo.validar(delegado, policy);
        final var comando = new ValidarTokenMatriculaInputPort.Comando(null, "123456", "10.1.2.3", USUARIO);

        for (int i = 0; i < 5; i++) {
            assertThrows(ResourceNotFoundException.class, () -> puerto.execute(comando));
        }
        assertThrows(TooManyRequestsException.class, () -> puerto.execute(comando));

        verify(delegado, org.mockito.Mockito.times(5)).execute(comando);
    }

    @Test
    void validar_anonimo_no_pasa_por_el_bloqueo_por_usuario() {
        final ValidarTokenMatriculaInputPort delegado = mock(ValidarTokenMatriculaInputPort.class);
        when(delegado.execute(any())).thenThrow(new ResourceNotFoundException(MatriculaQrErrorCode.MQR_001));
        final var puerto = MatriculaQrConBloqueo.validar(delegado, policy);
        final var anonimo = new ValidarTokenMatriculaInputPort.Comando(null, "123456", "10.1.2.3");

        for (int i = 0; i < 12; i++) {
            assertThrows(ResourceNotFoundException.class, () -> puerto.execute(anonimo));
        }

        verify(delegado, org.mockito.Mockito.times(12)).execute(anonimo);
    }

    @Test
    void matricular_se_bloquea_tras_cinco_codigos_invalidos_y_comparte_el_contador_con_validar() {
        final ValidarTokenMatriculaInputPort validarDelegado = mock(ValidarTokenMatriculaInputPort.class);
        final MatricularEstudianteAutenticadoInputPort matricularDelegado = mock(MatricularEstudianteAutenticadoInputPort.class);
        when(validarDelegado.execute(any())).thenThrow(new ResourceNotFoundException(MatriculaQrErrorCode.MQR_001));
        when(matricularDelegado.execute(any())).thenThrow(new ResourceNotFoundException(MatriculaQrErrorCode.MQR_001));
        final var validar = MatriculaQrConBloqueo.validar(validarDelegado, policy);
        final var matricular = MatriculaQrConBloqueo.matricular(matricularDelegado, policy);

        for (int i = 0; i < 3; i++) {
            assertThrows(ResourceNotFoundException.class,
                    () -> validar.execute(new ValidarTokenMatriculaInputPort.Comando(null, "123456", "10.1.2.3", USUARIO)));
        }
        final var comandoMatricula = new MatricularEstudianteAutenticadoInputPort.Comando(null, "654321", "10.1.2.3", USUARIO);
        for (int i = 0; i < 2; i++) {
            assertThrows(ResourceNotFoundException.class, () -> matricular.execute(comandoMatricula));
        }

        assertThrows(TooManyRequestsException.class, () -> matricular.execute(comandoMatricula));
        verify(matricularDelegado, org.mockito.Mockito.times(2)).execute(comandoMatricula);
    }

    @Test
    void un_acierto_de_matricula_no_suma_fallos() {
        final MatricularEstudianteAutenticadoInputPort delegado = mock(MatricularEstudianteAutenticadoInputPort.class);
        when(delegado.execute(any())).thenReturn(new MatricularEstudianteAutenticadoInputPort.Resultado(UUID.randomUUID()));
        final var puerto = MatriculaQrConBloqueo.matricular(delegado, policy);

        for (int i = 0; i < 12; i++) {
            puerto.execute(new MatricularEstudianteAutenticadoInputPort.Comando(null, "123456", "10.1.2.3", USUARIO));
        }

        verify(delegado, org.mockito.Mockito.times(12)).execute(any());
        verify(delegado, never()).execute(null);
    }

    @Test
    void los_envoltorios_exigen_sus_dependencias() {
        assertThrows(NullPointerException.class, () -> MatriculaQrConBloqueo.validar(null, policy));
        assertThrows(NullPointerException.class, () -> MatriculaQrConBloqueo.validar(mock(ValidarTokenMatriculaInputPort.class), null));
        assertThrows(NullPointerException.class, () -> MatriculaQrConBloqueo.matricular(null, policy));
        assertThrows(NullPointerException.class,
                () -> MatriculaQrConBloqueo.matricular(mock(MatricularEstudianteAutenticadoInputPort.class), null));
    }
}
