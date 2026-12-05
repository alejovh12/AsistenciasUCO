package co.edu.uco.asistenciasuco.application.secondaryports.storage;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Puerto secundario de la depuracion de soportes en borrador (TD-CULM001-D-04). SQL Server decide cuales vencieron (plazo en el
 * parametro ARCHIVO/DIAS_DEPURACION_BORRADOR) y aplica la marca; los bytes viven en {@link FileStoragePort}.
 */
public interface SoporteBorradorDepuracionPort {

    /**
     * Soportes en borrador, sin solicitud, cuyo registro supero el plazo, del mas antiguo al mas reciente.
     *
     * @throws SoporteArchivoMetadataPort.SoporteMetadataNoDisponibleException fallo tecnico de la consulta
     */
    List<SoporteBorradorVencido> consultarVencidos(int maximoRegistros);

    /**
     * Marca el soporte como huerfano una vez borrado su objeto.
     *
     * @throws SoporteArchivoMetadataPort.SoporteMetadataRechazadaException  la DB rechazo la marca (no elegible o inexistente)
     * @throws SoporteArchivoMetadataPort.SoporteMetadataNoDisponibleException fallo tecnico
     */
    void marcarHuerfano(UUID idArchivoSoporte);

    record SoporteBorradorVencido(UUID idArchivoSoporte, UUID usuarioPropietario, Instant fechaRegistroUtc) {
    }
}
