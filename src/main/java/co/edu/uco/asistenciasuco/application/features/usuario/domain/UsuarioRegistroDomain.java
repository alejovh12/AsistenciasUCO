package co.edu.uco.asistenciasuco.application.features.usuario.domain;

import co.edu.uco.asistenciasuco.application.exception.validation.ValidationException;
import co.edu.uco.asistenciasuco.application.features.tipoidentificacion.exception.TipoIdentificacionErrorCode;
import co.edu.uco.asistenciasuco.application.features.usuario.domain.rules.NombrePersonaRule;
import co.edu.uco.asistenciasuco.application.features.usuario.exception.UsuarioErrorCode;
import co.edu.uco.asistenciasuco.crosscutting.util.TextHelper;
import co.edu.uco.asistenciasuco.crosscutting.validation.ValidationHelper;

import co.edu.uco.asistenciasuco.crosscutting.validation.NumeroIdentificacion;
import java.util.Locale;
import java.util.UUID;

/**
 * Reglas compartidas para registrar datos base de usuario.
 */
public final class UsuarioRegistroDomain {

    private static final UUID EMPTY_UUID = new UUID(0L, 0L);
    private static final int MAX_LENGTH_CORREO = 100;

    private final UUID tipoIdentificacionId;
    private final String numeroIdentificacion;
    private final String primerApellido;
    private final String segundoApellido;
    private final String primerNombre;
    private final String segundoNombre;
    private final String correo;

    private UsuarioRegistroDomain(
            final UUID tipoIdentificacionId,
            final String numeroIdentificacion,
            final String primerApellido,
            final String segundoApellido,
            final String primerNombre,
            final String segundoNombre,
            final String correo
    ) {
        this.tipoIdentificacionId = tipoIdentificacionId;
        this.numeroIdentificacion = numeroIdentificacion;
        this.primerApellido = primerApellido;
        this.segundoApellido = segundoApellido;
        this.primerNombre = primerNombre;
        this.segundoNombre = segundoNombre;
        this.correo = correo;
    }

    public static UsuarioRegistroDomain crear(
            final UUID tipoIdentificacionId,
            final String numeroIdentificacion,
            final String primerApellido,
            final String segundoApellido,
            final String primerNombre,
            final String segundoNombre,
            final String correo
    ) {
        final String numeroIdentificacionValidado = validarNumeroIdentificacion(numeroIdentificacion);
        return new UsuarioRegistroDomain(
                validarTipoIdentificacion(tipoIdentificacionId),
                numeroIdentificacionValidado,
                validarNombreObligatorio(
                        primerApellido,
                        UsuarioErrorCode.ERR_PRIMER_APELLIDO_REQUERIDO
                ),
                validarNombreOpcional(segundoApellido),
                validarNombreObligatorio(
                        primerNombre,
                        UsuarioErrorCode.ERR_PRIMER_NOMBRE_REQUERIDO
                ),
                validarNombreOpcional(segundoNombre),
                validarCorreo(correo)
        );
    }

    private static UUID validarTipoIdentificacion(final UUID tipoIdentificacionId) {
        if (tipoIdentificacionId == null) {
            throw new ValidationException(TipoIdentificacionErrorCode.ERR_TIPO_IDENTIFICACION_REQUERIDA);
        }
        if (EMPTY_UUID.equals(tipoIdentificacionId)) {
            throw new ValidationException(TipoIdentificacionErrorCode.ERR_TIPO_IDENTIFICACION_INVALIDA);
        }
        return tipoIdentificacionId;
    }

    /** TD-006: valida y normaliza (recorta y sube a mayusculas) el numero de identificacion; reutilizable por otros dominios. */
    public static String validarNumeroIdentificacion(final String numeroIdentificacion) {
        if (numeroIdentificacion == null || numeroIdentificacion.trim().isEmpty()) {
            throw new ValidationException(UsuarioErrorCode.ERR_NUMERO_IDENTIFICACION_REQUERIDO);
        }
        if (!NumeroIdentificacion.esValido(numeroIdentificacion)) {
            throw new ValidationException(UsuarioErrorCode.ERR_NUMERO_IDENTIFICACION_INVALIDO);
        }
        return NumeroIdentificacion.normalizar(numeroIdentificacion);
    }

    private static String validarNombreObligatorio(
            final String valor,
            final UsuarioErrorCode requiredCode
    ) {
        return NombrePersonaRule.validarObligatorio(normalizarNombre(valor), requiredCode);
    }

    private static String validarNombreOpcional(final String valor) {
        return NombrePersonaRule.validarOpcional(normalizarNombre(valor));
    }

    private static String normalizarNombre(final String valor) {
        final String normalizado = ValidationHelper.normalizeSpaces(valor);
        return normalizado == null ? null : normalizado.toUpperCase(Locale.ROOT);
    }

    private static String validarCorreo(final String correo) {
        final String normalizado = TextHelper.normalizeTrimLower(correo);
        if (TextHelper.isNullOrBlank(normalizado)) {
            throw new ValidationException(UsuarioErrorCode.ERR_CORREO_REQUERIDO);
        }
        if (normalizado.length() > MAX_LENGTH_CORREO) {
            throw new ValidationException(UsuarioErrorCode.ERR_CORREO_LONGITUD_INVALIDA);
        }
        if (!ValidationHelper.isValidEmail(normalizado)) {
            throw new ValidationException(UsuarioErrorCode.ERR_CORREO_FORMATO_INVALIDO);
        }
        return normalizado;
    }

    public UUID getTipoIdentificacionId() {
        return tipoIdentificacionId;
    }

    public String getNumeroIdentificacion() {
        return numeroIdentificacion;
    }

    public String getPrimerApellido() {
        return primerApellido;
    }

    public String getSegundoApellido() {
        return segundoApellido;
    }

    public String getPrimerNombre() {
        return primerNombre;
    }

    public String getSegundoNombre() {
        return segundoNombre;
    }

    public String getCorreo() {
        return correo;
    }

}
