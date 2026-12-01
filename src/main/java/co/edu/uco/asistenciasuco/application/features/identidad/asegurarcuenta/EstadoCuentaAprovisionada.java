package co.edu.uco.asistenciasuco.application.features.identidad.asegurarcuenta;

/**
 * Estado de la cuenta de identidad tras aprovisionarla (CULM-001 D.4). E2E H-53: cada estado tiene un codigo del catalogo de
 * mensajes ({@code CTA_001..CTA_003}) cuyo texto es la etiqueta institucional que se muestra en lugar del codigo del estado.
 */
public enum EstadoCuentaAprovisionada {
    /** La cuenta existe y esta habilitada. */
    ACTIVA("CTA_001"),
    /** Cuenta nueva creada deshabilitada hasta que el titular verifique su correo (IDENT-001). */
    PENDIENTE_VERIFICACION("CTA_002"),
    /** El proveedor de identidad fallo: la base de datos quedo confirmada y el desfase registrado; se repara al repetir. */
    PENDIENTE_SINCRONIZACION("CTA_003");

    private final String codigoMensaje;

    EstadoCuentaAprovisionada(final String codigoMensaje) {
        this.codigoMensaje = codigoMensaje;
    }

    /** Codigo del catalogo de mensajes con la etiqueta institucional del estado. */
    public String codigoMensaje() {
        return codigoMensaje;
    }
}
