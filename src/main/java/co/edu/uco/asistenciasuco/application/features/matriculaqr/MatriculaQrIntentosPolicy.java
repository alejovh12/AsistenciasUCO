package co.edu.uco.asistenciasuco.application.features.matriculaqr;

import co.edu.uco.asistenciasuco.application.exception.ApplicationException;
import co.edu.uco.asistenciasuco.application.exception.business.TooManyRequestsException;
import co.edu.uco.asistenciasuco.application.features.matriculaqr.exception.MatriculaQrErrorCode;
import co.edu.uco.asistenciasuco.application.secondaryports.catalog.ParameterCatalogPort;
import co.edu.uco.asistenciasuco.application.secondaryports.security.BloqueoIntentosFallidosPort;

import java.time.Duration;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Supplier;

/**
 * E2E-C (H-41): bloqueo del estudiante autenticado que prueba codigos de matricula (token o PIN) invalidos. Tras
 * {@code MATRICULA_QR/PIN_MAX_FALLOS} fallos (por defecto 5) dentro de {@code MATRICULA_QR/PIN_VENTANA_MINUTOS} minutos (por
 * defecto 15) la clave (el sub del JWT) recibe 429 {@code MQR_010} con la espera restante, tambien si el siguiente codigo fuera
 * correcto. Solo cuentan los codigos invalidos ({@code MQR_001}); los aciertos y los demas rechazos (cupo, ya matriculado, red) no.
 */
public final class MatriculaQrIntentosPolicy {

    public static final int MAX_FALLOS_POR_DEFECTO = 5;
    public static final int VENTANA_MINUTOS_POR_DEFECTO = 15;
    static final String CLAVE_MAX_FALLOS = "PIN_MAX_FALLOS";
    static final String CLAVE_VENTANA_MINUTOS = "PIN_VENTANA_MINUTOS";
    private static final String PREFIJO_CLAVE = "matricula-pin:";

    private final ParameterCatalogPort parametros;
    private final BloqueoIntentosFallidosPort bloqueo;

    public MatriculaQrIntentosPolicy(final ParameterCatalogPort parametros, final BloqueoIntentosFallidosPort bloqueo) {
        this.parametros = Objects.requireNonNull(parametros, "ParameterCatalogPort es obligatorio.");
        this.bloqueo = Objects.requireNonNull(bloqueo, "BloqueoIntentosFallidosPort es obligatorio.");
    }

    /** Ejecuta la operacion con el usuario autenticado: 429 si esta bloqueado; un codigo invalido (MQR_001) cuenta como fallo. */
    public <T> T ejecutar(final UUID idUsuario, final Supplier<T> operacion) {
        Objects.requireNonNull(idUsuario, "El usuario autenticado es obligatorio.");
        final String clave = PREFIJO_CLAVE + idUsuario;
        final Duration ventana = Duration.ofMinutes(entero(CLAVE_VENTANA_MINUTOS, VENTANA_MINUTOS_POR_DEFECTO));
        final long espera = bloqueo.segundosDeBloqueo(clave, entero(CLAVE_MAX_FALLOS, MAX_FALLOS_POR_DEFECTO), ventana);
        if (espera > 0) {
            throw new TooManyRequestsException(MatriculaQrErrorCode.MQR_010, new Object[]{textoEspera(espera)}, espera);
        }
        try {
            return operacion.get();
        } catch (final ApplicationException exception) {
            if (MatriculaQrErrorCode.MQR_001.code().equals(exception.getCode())) {
                bloqueo.registrarFallo(clave, ventana);
            }
            throw exception;
        }
    }

    private int entero(final String clave, final int porDefecto) {
        try {
            return parametros.getParameter(MatriculaQrAccesoPolicy.GRUPO, clave)
                    .map(valor -> {
                        try {
                            return Math.max(1, Integer.parseInt(valor.strip()));
                        } catch (final NumberFormatException _) {
                            return porDefecto;
                        }
                    })
                    .orElse(porDefecto);
        } catch (final ParameterCatalogPort.ParameterCatalogException _) {
            return porDefecto;
        }
    }

    /** "45 segundos", "1 minuto", "10 minutos": por debajo de un minuto en segundos; desde un minuto, en minutos hacia arriba. */
    static String textoEspera(final long segundos) {
        if (segundos < 60L) {
            return segundos == 1L ? "1 segundo" : segundos + " segundos";
        }
        final long minutos = (segundos + 59L) / 60L;
        return minutos == 1L ? "1 minuto" : minutos + " minutos";
    }
}
