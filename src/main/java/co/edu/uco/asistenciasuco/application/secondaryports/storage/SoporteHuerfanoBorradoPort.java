package co.edu.uco.asistenciasuco.application.secondaryports.storage;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Puerto secundario del reintento del borrado de objetos de soportes huerfanos (TD-130). Un soporte pasa a huerfano ANTES de borrar su
 * objeto en {@link FileStoragePort}; SQL Server recuerda cuales huerfanos aun no confirmaron ese borrado, de modo que un fallo del
 * almacenamiento se reintente en la pasada siguiente en lugar de dejar el objeto sin dueno.
 */
public interface SoporteHuerfanoBorradoPort {

    /**
     * Huerfanos cuyo objeto aun no se confirmo como borrado, del cambio de estado mas antiguo al mas reciente.
     *
     * @throws SoporteArchivoMetadataPort.SoporteMetadataNoDisponibleException fallo tecnico de la consulta
     */
    List<SoporteHuerfanoPendiente> consultarPendientesBorrado(int maximoRegistros);

    /**
     * Registra que el objeto del soporte huerfano ya se borro (o ya no existia). Idempotente en la BD.
     *
     * @throws SoporteArchivoMetadataPort.SoporteMetadataRechazadaException  la DB rechazo la marca (inexistente o no huerfano)
     * @throws SoporteArchivoMetadataPort.SoporteMetadataNoDisponibleException fallo tecnico
     */
    void marcarObjetoBorrado(UUID idArchivoSoporte);

    record SoporteHuerfanoPendiente(UUID idArchivoSoporte, UUID usuarioPropietario, Instant fechaCambioEstadoUtc) {
    }
}
