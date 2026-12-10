package co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.notification.verificacion;

import co.edu.uco.asistenciasuco.application.exception.business.ConflictException;
import co.edu.uco.asistenciasuco.application.exception.business.ResourceNotFoundException;
import co.edu.uco.asistenciasuco.application.exception.validation.ValidationException;
import co.edu.uco.asistenciasuco.application.secondaryports.notification.Notificacion;
import co.edu.uco.asistenciasuco.crosscutting.util.TokenHashHelper;
import co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.notification.outbox.NotificacionNoEntregableException;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

/**
 * IDENT-001: emite el enlace de verificacion de correo <b>al entregar</b> el aviso. El token (32 bytes de
 * {@link SecureRandom} en base64url) nunca se persiste ni se registra en logs: solo su SHA-256 llega a la base de datos.
 * IDENT-002: el aviso de activacion ({@code ACTIVACION_CUENTA}) usa el mismo token con la ruta {@code /activar-cuenta}.
 * El enlace usa el fragmento {@code #token=} para que el token no viaje en la peticion HTTP de la pagina ni en
 * {@code Referer}.
 * Idempotencia por aviso: registrar un token revoca el activo anterior del usuario, asi que reemitirlo en cada intento de
 * despacho podia invalidar el enlace que ya habia llegado (2xx perdido tras entregar). Por eso el token se emite una sola vez por
 * aviso del outbox y los reintentos reenvian el mismo enlace; el token vive solo en memoria (acotado y con vencimiento menor que el
 * TTL del token).
 * <p>TD-126: si el proceso se reinicia entre intentos, el token en memoria se pierde. Con {@code claveDerivacion} configurada el
 * token deja de ser aleatorio: es {@code HMAC-SHA256(clave, idNotificacion)} en base64url (43 caracteres, igual que antes), asi que un
 * reintento tras reiniciar deriva EXACTAMENTE el mismo token y {@code usp_emitir_token_verificacion_correo} (idempotente por hash)
 * no revoca el enlace ya entregado. Nada nuevo se persiste: en la base de datos sigue habiendo solo el SHA-256, y sin la clave
 * (que vive en la configuracion segura del backend) el token no se puede reconstruir ni con acceso a la tabla del outbox. Sin clave
 * configurada se conserva el comportamiento anterior (token aleatorio, perdido al reiniciar).</p>
 * Un correo ya verificado, un usuario inexistente o un aviso obsoleto (su token ya fue usado, revocado o vencio) es un fallo
 * permanente; cualquier otro, reintentable.
 */
public final class VerificacionCorreoMarcadorProvider implements MarcadorDinamicoProvider {

    static final String RUTA_VERIFICACION = "/verificar-correo#token=";
    static final String RUTA_ACTIVACION = "/activar-cuenta#token=";
    static final String MARCADOR_ENLACE = "enlace";
    private static final int BYTES_TOKEN = 32;
    static final int MIN_BYTES_CLAVE = 32;
    private static final String ALGORITMO_HMAC = "HmacSHA256";
    private static final long MAX_AVISOS_RECORDADOS = 10_000;
    /** Menor que TTL_HORAS (24 h) del token: pasado ese tiempo un reintento ya debe emitir un enlace vigente. */
    private static final Duration VIGENCIA_ENLACE_RECORDADO = Duration.ofHours(12);

    private final TokenVerificacionCorreoRepository repositorio;
    private final String platformUrl;
    private final SecureRandom random;
    private final byte[] claveDerivacion;
    private final Cache<UUID, String> enlacesPorAviso = Caffeine.newBuilder()
            .maximumSize(MAX_AVISOS_RECORDADOS).expireAfterWrite(VIGENCIA_ENLACE_RECORDADO).build();

    public VerificacionCorreoMarcadorProvider(
            final TokenVerificacionCorreoRepository repositorio,
            final String platformUrl,
            final SecureRandom random
    ) {
        this(repositorio, platformUrl, random, null);
    }

    /**
     * @param claveDerivacion clave (al menos {@value #MIN_BYTES_CLAVE} bytes) para derivar el token del aviso del outbox, o
     *                        {@code null}/vacia para tokens aleatorios
     */
    public VerificacionCorreoMarcadorProvider(
            final TokenVerificacionCorreoRepository repositorio,
            final String platformUrl,
            final SecureRandom random,
            final byte[] claveDerivacion
    ) {
        if (claveDerivacion != null && claveDerivacion.length > 0 && claveDerivacion.length < MIN_BYTES_CLAVE) {
            throw new IllegalArgumentException("La clave de derivacion del enlace debe tener al menos " + MIN_BYTES_CLAVE + " bytes.");
        }
        this.claveDerivacion = claveDerivacion == null || claveDerivacion.length == 0 ? null : claveDerivacion.clone();
        this.repositorio = Objects.requireNonNull(repositorio, "TokenVerificacionCorreoRepository es obligatorio.");
        this.random = Objects.requireNonNull(random, "SecureRandom es obligatorio.");
        this.platformUrl = platformUrl == null ? "" : platformUrl.strip();
    }

    @Override
    public Map<String, String> resolver(final String tipo, final List<UUID> idsUsuarios)
            throws NotificacionNoEntregableException {
        return resolver(null, tipo, idsUsuarios);
    }

    @Override
    public Map<String, String> resolver(final UUID idNotificacion, final String tipo, final List<UUID> idsUsuarios)
            throws NotificacionNoEntregableException {
        final String ruta;
        if (Notificacion.TIPO_VERIFICACION_CORREO.equals(tipo)) {
            ruta = RUTA_VERIFICACION;
        } else if (Notificacion.TIPO_ACTIVACION_CUENTA.equals(tipo)) {
            ruta = RUTA_ACTIVACION;
        } else {
            return Map.of();
        }
        if (idsUsuarios == null || idsUsuarios.size() != 1) {
            throw new NotificacionNoEntregableException(
                    "El aviso de verificacion de correo exige exactamente un destinatario.");
        }
        if (platformUrl.isEmpty()) {
            throw new NotificacionNoEntregableException(
                    "No hay URL de plataforma configurada para armar el enlace de verificacion.");
        }

        final String recordado = idNotificacion == null ? null : enlacesPorAviso.getIfPresent(idNotificacion);
        if (recordado != null) {
            return Map.of(MARCADOR_ENLACE, recordado);
        }

        final String token = nuevoToken(idNotificacion);

        try {
            repositorio.registrar(idsUsuarios.getFirst(), TokenHashHelper.sha256(token));
        } catch (final ConflictException | ResourceNotFoundException exception) {
            if (exception instanceof ConflictException conflicto && conflicto.esDeOrigenNativo()) {
                // Un error nativo de SQL Server no dice que el usuario ya verifico: se propaga como fallo reintentable.
                throw conflicto;
            }
            throw new NotificacionNoEntregableException(
                    "El usuario ya verifico su correo o no esta disponible para verificarlo.", exception);
        } catch (final ValidationException exception) {
            // TD-126: el hash ya existe y dejo de estar vigente (usado, revocado o vencido): el aviso es obsoleto.
            throw new NotificacionNoEntregableException("El enlace de este aviso ya no esta vigente.", exception);
        }
        final String enlace = baseSinBarraFinal() + ruta + token;
        if (idNotificacion != null) {
            enlacesPorAviso.put(idNotificacion, enlace);
        }
        return Map.of(MARCADOR_ENLACE, enlace);
    }

    /** Token del aviso: derivado de la clave y el id del aviso (TD-126) o aleatorio si no hay clave ni id. */
    private String nuevoToken(final UUID idNotificacion) {
        final byte[] bytes;
        if (claveDerivacion != null && idNotificacion != null) {
            try {
                final Mac mac = Mac.getInstance(ALGORITMO_HMAC);
                mac.init(new SecretKeySpec(claveDerivacion, ALGORITMO_HMAC));
                bytes = mac.doFinal(idNotificacion.toString().getBytes(StandardCharsets.UTF_8));
            } catch (final GeneralSecurityException exception) {
                throw new IllegalStateException("No fue posible derivar el token de verificacion.", exception);
            }
        } else {
            bytes = new byte[BYTES_TOKEN];
            random.nextBytes(bytes);
        }
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String baseSinBarraFinal() {
        return platformUrl.endsWith("/") ? platformUrl.substring(0, platformUrl.length() - 1) : platformUrl;
    }
}
