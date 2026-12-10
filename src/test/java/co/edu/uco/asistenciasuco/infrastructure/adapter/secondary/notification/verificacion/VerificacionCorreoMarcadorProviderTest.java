package co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.notification.verificacion;

import co.edu.uco.asistenciasuco.application.exception.business.ConflictException;
import co.edu.uco.asistenciasuco.application.exception.business.ResourceNotFoundException;
import co.edu.uco.asistenciasuco.application.secondaryports.notification.Notificacion;
import co.edu.uco.asistenciasuco.crosscutting.util.TokenHashHelper;
import co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.notification.outbox.NotificacionNoEntregableException;
import org.junit.jupiter.api.Test;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * IDENT-001 BE-M01..BE-M04: el token se genera al entregar, solo su SHA-256 llega a la base de datos y el enlace usa el
 * fragmento {@code #token=}. Un correo ya verificado es un fallo permanente; cualquier otro fallo es reintentable.
 */
class VerificacionCorreoMarcadorProviderTest {

    private static final String PLATFORM_URL = "https://asistencia.uco.edu.co";
    private static final UUID USUARIO = UUID.fromString("93641bab-e3cd-485c-b275-47e7b731e18c");

    private final List<UUID> usuarios = new ArrayList<>();
    private final List<byte[]> hashes = new ArrayList<>();

    private TokenVerificacionCorreoRepository repositorioOk() {
        return (idUsuario, hash) -> {
            usuarios.add(idUsuario);
            hashes.add(hash);
        };
    }

    private VerificacionCorreoMarcadorProvider provider(final TokenVerificacionCorreoRepository repositorio, final String url) {
        return new VerificacionCorreoMarcadorProvider(repositorio, url, new SecureRandom());
    }

    @Test
    void BE_M01_genera_un_token_de_43_caracteres_y_guarda_solo_su_hash() throws NotificacionNoEntregableException {
        final List<UUID> destinatarios = List.of(USUARIO);
        final Map<String, String> marcadores =
                provider(repositorioOk(), PLATFORM_URL).resolver(Notificacion.TIPO_VERIFICACION_CORREO, destinatarios);

        final String enlace = marcadores.get("enlace");
        final String prefijo = PLATFORM_URL + "/verificar-correo#token=";
        assertTrue(enlace.startsWith(prefijo), enlace);
        final String token = enlace.substring(prefijo.length());
        assertEquals(43, token.length());
        assertTrue(TokenHashHelper.esFormatoValido(token));
        assertEquals(List.of(USUARIO), usuarios);
        assertEquals(1, hashes.size());
        assertArrayEquals(TokenHashHelper.sha256(token), hashes.getFirst());
        assertFalse(Arrays.toString(hashes.getFirst()).contains(token));
    }

    @Test
    void BE_M01_la_url_con_barra_final_no_duplica_la_barra() throws NotificacionNoEntregableException {
        final List<UUID> destinatarios = List.of(USUARIO);
        final Map<String, String> marcadores = provider(repositorioOk(), PLATFORM_URL + "/")
                .resolver(Notificacion.TIPO_VERIFICACION_CORREO, destinatarios);

        assertTrue(marcadores.get("enlace").startsWith(PLATFORM_URL + "/verificar-correo#token="));
    }

    @Test
    void BE_M01_cada_llamada_emite_un_token_distinto() throws NotificacionNoEntregableException {
        final VerificacionCorreoMarcadorProvider provider = provider(repositorioOk(), PLATFORM_URL);
        final List<UUID> destinatarios = List.of(USUARIO);

        final String primero = provider.resolver(Notificacion.TIPO_VERIFICACION_CORREO, destinatarios).get("enlace");
        final String segundo = provider.resolver(Notificacion.TIPO_VERIFICACION_CORREO, destinatarios).get("enlace");

        assertNotEquals(primero, segundo);
    }

    private static final byte[] CLAVE = "clave-de-derivacion-de-prueba-0123456789".getBytes(java.nio.charset.StandardCharsets.UTF_8);

    /** TD-126: tras un reinicio (proveedor nuevo, cache vacia) el mismo aviso produce exactamente el mismo enlace. */
    @Test
    void TD126_con_clave_el_mismo_aviso_produce_el_mismo_enlace_aunque_el_proceso_se_reinicie() throws NotificacionNoEntregableException {
        final UUID aviso = UUID.randomUUID();
        final List<UUID> destinatarios = List.of(USUARIO);
        final String antes = new VerificacionCorreoMarcadorProvider(repositorioOk(), PLATFORM_URL, new SecureRandom(), CLAVE)
                .resolver(aviso, Notificacion.TIPO_VERIFICACION_CORREO, destinatarios).get("enlace");

        final String despuesDelReinicio = new VerificacionCorreoMarcadorProvider(repositorioOk(), PLATFORM_URL, new SecureRandom(), CLAVE)
                .resolver(aviso, Notificacion.TIPO_VERIFICACION_CORREO, destinatarios).get("enlace");

        assertEquals(antes, despuesDelReinicio);
        assertArrayEquals(hashes.get(0), hashes.get(1));
        final String token = antes.substring((PLATFORM_URL + "/verificar-correo#token=").length());
        assertEquals(43, token.length());
        assertTrue(TokenHashHelper.esFormatoValido(token));
    }

    @Test
    void TD126_avisos_distintos_o_claves_distintas_producen_tokens_distintos() throws NotificacionNoEntregableException {
        final List<UUID> destinatarios = List.of(USUARIO);
        final var provider = new VerificacionCorreoMarcadorProvider(repositorioOk(), PLATFORM_URL, new SecureRandom(), CLAVE);
        final String uno = provider.resolver(UUID.randomUUID(), Notificacion.TIPO_VERIFICACION_CORREO, destinatarios).get("enlace");
        final String dos = provider.resolver(UUID.randomUUID(), Notificacion.TIPO_VERIFICACION_CORREO, destinatarios).get("enlace");
        assertNotEquals(uno, dos);

        final UUID aviso = UUID.randomUUID();
        final String conOtraClave = new VerificacionCorreoMarcadorProvider(repositorioOk(), PLATFORM_URL, new SecureRandom(),
                "otra-clave-de-derivacion-distinta-0123456789".getBytes(java.nio.charset.StandardCharsets.UTF_8))
                .resolver(aviso, Notificacion.TIPO_VERIFICACION_CORREO, destinatarios).get("enlace");
        final String conClave = provider.resolver(aviso, Notificacion.TIPO_VERIFICACION_CORREO, destinatarios).get("enlace");
        assertNotEquals(conOtraClave, conClave);
    }

    @Test
    void TD126_una_clave_corta_se_rechaza_y_una_vacia_equivale_a_no_tener_clave() throws NotificacionNoEntregableException {
        assertThrows(IllegalArgumentException.class,
                () -> new VerificacionCorreoMarcadorProvider(repositorioOk(), PLATFORM_URL, new SecureRandom(), new byte[8]));

        final var sinClave = new VerificacionCorreoMarcadorProvider(repositorioOk(), PLATFORM_URL, new SecureRandom(), new byte[0]);
        final UUID aviso = UUID.randomUUID();
        final String uno = sinClave.resolver(aviso, Notificacion.TIPO_VERIFICACION_CORREO, List.of(USUARIO)).get("enlace");
        final String otro = new VerificacionCorreoMarcadorProvider(repositorioOk(), PLATFORM_URL, new SecureRandom(), null)
                .resolver(aviso, Notificacion.TIPO_VERIFICACION_CORREO, List.of(USUARIO)).get("enlace");
        assertNotEquals(uno, otro);
    }

    @Test
    void TD126_un_aviso_obsoleto_cuyo_token_ya_no_esta_vigente_es_un_fallo_permanente() {
        final var provider = new VerificacionCorreoMarcadorProvider((idUsuario, hash) -> {
            throw new co.edu.uco.asistenciasuco.application.exception.validation.ValidationException(
                    co.edu.uco.asistenciasuco.application.features.usuario.exception.VerificacionCorreoErrorCode.VCE_002);
        }, PLATFORM_URL, new SecureRandom(), CLAVE);

        assertThrows(NotificacionNoEntregableException.class,
                () -> provider.resolver(UUID.randomUUID(), Notificacion.TIPO_VERIFICACION_CORREO, List.of(USUARIO)));
    }

    @Test
    void el_mismo_aviso_del_outbox_conserva_su_token_aunque_se_reintente() throws NotificacionNoEntregableException {
        final VerificacionCorreoMarcadorProvider provider = provider(repositorioOk(), PLATFORM_URL);
        final UUID aviso = UUID.randomUUID();
        final List<UUID> destinatarios = List.of(USUARIO);

        final String primero = provider.resolver(aviso, Notificacion.TIPO_VERIFICACION_CORREO, destinatarios).get("enlace");
        final String reintento = provider.resolver(aviso, Notificacion.TIPO_VERIFICACION_CORREO, destinatarios).get("enlace");
        final String otroAviso = provider.resolver(UUID.randomUUID(), Notificacion.TIPO_VERIFICACION_CORREO, destinatarios).get("enlace");

        assertEquals(primero, reintento);
        assertNotEquals(primero, otroAviso);
        assertEquals(2, hashes.size(), "solo un registro por aviso: un reintento no revoca el enlace ya entregado");
    }

    @Test
    void si_el_registro_falla_el_reintento_vuelve_a_intentarlo_en_lugar_de_recordar_un_token_no_registrado() throws NotificacionNoEntregableException {
        final int[] llamadas = {0};
        final VerificacionCorreoMarcadorProvider provider = provider((idUsuario, hash) -> {
            if (llamadas[0]++ == 0) {
                throw new IllegalStateException("BD caida");
            }
            hashes.add(hash);
        }, PLATFORM_URL);
        final UUID aviso = UUID.randomUUID();
        final List<UUID> destinatarios = List.of(USUARIO);

        assertThrows(IllegalStateException.class,
                () -> provider.resolver(aviso, Notificacion.TIPO_VERIFICACION_CORREO, destinatarios));
        final String enlace = provider.resolver(aviso, Notificacion.TIPO_VERIFICACION_CORREO, destinatarios).get("enlace");

        assertEquals(1, hashes.size());
        assertTrue(enlace.contains("#token="));
    }

    @Test
    void otros_tipos_no_emiten_token_ni_marcadores() throws NotificacionNoEntregableException {
        final List<UUID> destinatarios = List.of(USUARIO);
        final Map<String, String> marcadores =
                provider(repositorioOk(), PLATFORM_URL).resolver(Notificacion.TIPO_RETIRO_ESTUDIANTE_GRUPO, destinatarios);

        assertTrue(marcadores.isEmpty());
        assertTrue(hashes.isEmpty());
    }

    @Test
    void exige_exactamente_un_destinatario() {
        final VerificacionCorreoMarcadorProvider provider = provider(repositorioOk(), PLATFORM_URL);

        final List<UUID> vacio = List.of();
        assertThrows(NotificacionNoEntregableException.class,
                () -> provider.resolver(Notificacion.TIPO_VERIFICACION_CORREO, vacio));

        final List<UUID> multiples = List.of(USUARIO, UUID.randomUUID());
        assertThrows(NotificacionNoEntregableException.class,
                () -> provider.resolver(Notificacion.TIPO_VERIFICACION_CORREO, multiples));
        assertTrue(hashes.isEmpty());
    }

    @Test
    void sin_url_de_plataforma_configurada_es_un_fallo_permanente_y_no_emite_token() {
        final VerificacionCorreoMarcadorProvider providerBlanco = provider(repositorioOk(), "  ");
        final List<UUID> destinatarios = List.of(USUARIO);
        assertThrows(NotificacionNoEntregableException.class,
                () -> providerBlanco.resolver(Notificacion.TIPO_VERIFICACION_CORREO, destinatarios));

        final VerificacionCorreoMarcadorProvider providerNulo = provider(repositorioOk(), null);
        assertThrows(NotificacionNoEntregableException.class,
                () -> providerNulo.resolver(Notificacion.TIPO_VERIFICACION_CORREO, destinatarios));
        assertTrue(hashes.isEmpty());
    }

    @Test
    void BE_M02_un_correo_ya_verificado_es_un_fallo_permanente() {
        final TokenVerificacionCorreoRepository yaVerificado = (idUsuario, hash) -> {
            throw new ConflictException("VCE_005", "El correo de este estudiante ya fue verificado.");
        };

        final VerificacionCorreoMarcadorProvider provider = provider(yaVerificado, PLATFORM_URL);
        final List<UUID> destinatarios = List.of(USUARIO);
        assertThrows(NotificacionNoEntregableException.class,
                () -> provider.resolver(Notificacion.TIPO_VERIFICACION_CORREO, destinatarios));
    }

    @Test
    void BE_M02_un_usuario_inexistente_o_inactivo_es_un_fallo_permanente() {
        final TokenVerificacionCorreoRepository inexistente = (idUsuario, hash) -> {
            throw new ResourceNotFoundException("El usuario no existe o no esta activo.");
        };

        final VerificacionCorreoMarcadorProvider provider = provider(inexistente, PLATFORM_URL);
        final List<UUID> destinatarios = List.of(USUARIO);
        assertThrows(NotificacionNoEntregableException.class,
                () -> provider.resolver(Notificacion.TIPO_VERIFICACION_CORREO, destinatarios));
    }

    @Test
    void BE_M03_un_fallo_tecnico_de_la_base_de_datos_se_propaga_para_reintentar() {
        final TokenVerificacionCorreoRepository caido = (idUsuario, hash) -> {
            throw new IllegalStateException("SQL Server no disponible.");
        };

        final VerificacionCorreoMarcadorProvider provider = provider(caido, PLATFORM_URL);
        final List<UUID> destinatarios = List.of(USUARIO);
        final IllegalStateException exception = assertThrows(IllegalStateException.class,
                () -> provider.resolver(Notificacion.TIPO_VERIFICACION_CORREO, destinatarios));
        assertEquals("SQL Server no disponible.", exception.getMessage());
    }

    @Test
    void los_colaboradores_son_obligatorios() {
        final SecureRandom random = new SecureRandom();
        assertThrows(NullPointerException.class,
                () -> new VerificacionCorreoMarcadorProvider(null, PLATFORM_URL, random));

        final TokenVerificacionCorreoRepository repo = repositorioOk();
        assertThrows(NullPointerException.class,
                () -> new VerificacionCorreoMarcadorProvider(repo, PLATFORM_URL, null));
    }
}
