package co.edu.uco.asistenciasuco.application.secondaryports.audit;

/**
 * H-06 / HU172: deja constancia en la auditoria de la aplicacion de cada cambio que un componente externo (Catalogo de
 * Parametros, MessageUcoLab) hace sobre los parametros y mensajes que usa la aplicacion.
 *
 * <p>El registro es de mejor esfuerzo: un fallo del adaptador nunca debe romper la sincronizacion.</p>
 */
public interface SincronizacionExternaAuditPort {

    /** Puerto que no registra nada (pruebas y composiciones sin auditoria). */
    SincronizacionExternaAuditPort NINGUNO = registro -> { };

    /** Registra un cambio sincronizado, rechazado o ignorado. */
    void registrar(RegistroSincronizacion registro);

    /**
     * @param origen        componente externo que origino el cambio.
     * @param accion        accion de auditoria, por ejemplo {@code SINCRONIZAR_PARAMETRO_EXTERNO}.
     * @param recurso       nombre del parametro ({@code GRUPO.CLAVE}) o codigo del mensaje; puede ser nulo si el evento no lo trae.
     * @param valorAnterior valor que tenia la BD antes del cambio; nulo si no se conoce.
     * @param valorNuevo    valor que dejo el cambio; nulo si no aplica.
     * @param exitoso       {@code true} si el cambio se aplico; {@code false} si se rechazo o se ignoro.
     * @param motivo        resultado detallado ({@code APLICADO}, {@code RECHAZADO}, {@code DESCONOCIDO}...).
     * @param idEvento      identificador del evento externo; nulo en la reconciliacion.
     * @param tipoEvento    tipo del evento externo ({@code MetadataUpdated}...) o {@code RECONCILIACION}.
     * @param actor         actor del evento externo si lo trae; nulo si no (se usa el actor de sistema del origen).
     */
    record RegistroSincronizacion(Origen origen, String accion, String recurso, String valorAnterior, String valorNuevo,
                                  boolean exitoso, String motivo, String idEvento, String tipoEvento, String actor) {
    }

    /** Componente externo que origina el cambio. */
    enum Origen {
        CATALOGO_PARAMETROS("Catalogo de Parametros", "PARAMETRO_CATALOGO_EXTERNO", "pulsar:catalogo-parametros"),
        MESSAGEUCOLAB("MessageUcoLab", "MENSAJE_CATALOGO_EXTERNO", "pulsar:messageucolab");

        private final String actorSistema;
        private final String tipoRecurso;
        private final String ruta;

        Origen(final String actorSistema, final String tipoRecurso, final String ruta) {
            this.actorSistema = actorSistema;
            this.tipoRecurso = tipoRecurso;
            this.ruta = ruta;
        }

        public String actorSistema() {
            return actorSistema;
        }

        public String tipoRecurso() {
            return tipoRecurso;
        }

        public String ruta() {
            return ruta;
        }
    }
}
