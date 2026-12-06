package co.edu.uco.asistenciasuco.application.features.archivo.depurarsoportesborrador.usecase.impl;

import co.edu.uco.asistenciasuco.application.features.archivo.depurarsoportesborrador.usecase.DepurarSoportesBorradorUseCase;
import co.edu.uco.asistenciasuco.application.secondaryports.storage.FileStoragePort;
import co.edu.uco.asistenciasuco.application.secondaryports.storage.FileStoragePort.ObjectNotFoundException;
import co.edu.uco.asistenciasuco.application.secondaryports.storage.SoporteBorradorDepuracionPort;
import co.edu.uco.asistenciasuco.application.secondaryports.storage.SoporteBorradorDepuracionPort.SoporteBorradorVencido;
import co.edu.uco.asistenciasuco.application.secondaryports.storage.SoporteHuerfanoBorradoPort;
import co.edu.uco.asistenciasuco.application.secondaryports.storage.SoporteHuerfanoBorradoPort.SoporteHuerfanoPendiente;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Depuracion de soportes en borrador que nunca se adjuntaron a una solicitud. El plazo (ARCHIVO/DIAS_DEPURACION_BORRADOR) lo aplica
 * la base de datos al consultar los vencidos; aqui, por cada uno y hasta el maximo por corrida, se marca PRIMERO la fila huerfana (el SP
 * revalida con UPDLOCK que siga sin solicitud) y SOLO si la marca tuvo exito se borra el objeto de storage (siempre, sin consultar
 * antes si existe). Asi, si un estudiante adjunta el borrador entre la consulta y la marca, la BD rechaza la marca y los bytes se
 * conservan. Un fallo en un soporte no detiene a los demas.
 *
 * <p>TD-130 (reintento por BD): tras borrar el objeto se registra el borrado en la BD ({@code fechaBorradoObjetoUtc}). Si el borrado
 * falla, el soporte queda huerfano SIN esa marca y en cada pasada, despues de los borradores vencidos, se reintenta el borrado de los
 * huerfanos pendientes que entrega la BD; un objeto que ya no existe equivale a borrado. Los soportes cuyo borrado ya se intento en
 * esta misma pasada no se repiten hasta la siguiente. Sin el puerto de huerfanos (constructor de tres argumentos) no hay reintento.</p>
 */
public final class DepurarSoportesBorradorUseCaseImpl implements DepurarSoportesBorradorUseCase {

    public static final int MAXIMO_PERMITIDO_POR_CORRIDA = 1000;
    private static final Logger LOGGER = LoggerFactory.getLogger(DepurarSoportesBorradorUseCaseImpl.class);

    private final SoporteBorradorDepuracionPort soportes;
    private final SoporteHuerfanoBorradoPort huerfanos;
    private final FileStoragePort almacenamiento;
    private final int maximoPorCorrida;

    public DepurarSoportesBorradorUseCaseImpl(
            final SoporteBorradorDepuracionPort soportes,
            final FileStoragePort almacenamiento,
            final int maximoPorCorrida
    ) {
        this(soportes, SinHuerfanosPendientes.INSTANCIA, almacenamiento, maximoPorCorrida);
    }

    public DepurarSoportesBorradorUseCaseImpl(
            final SoporteBorradorDepuracionPort soportes,
            final SoporteHuerfanoBorradoPort huerfanos,
            final FileStoragePort almacenamiento,
            final int maximoPorCorrida
    ) {
        this.soportes = Objects.requireNonNull(soportes, "SoporteBorradorDepuracionPort es obligatorio.");
        this.huerfanos = Objects.requireNonNull(huerfanos, "SoporteHuerfanoBorradoPort es obligatorio.");
        this.almacenamiento = Objects.requireNonNull(almacenamiento, "FileStoragePort es obligatorio.");
        if (maximoPorCorrida < 1 || maximoPorCorrida > MAXIMO_PERMITIDO_POR_CORRIDA) {
            throw new IllegalArgumentException("El maximo por corrida debe estar entre 1 y " + MAXIMO_PERMITIDO_POR_CORRIDA + ".");
        }
        this.maximoPorCorrida = maximoPorCorrida;
    }

    @Override
    public Resultado execute() {
        final List<SoporteBorradorVencido> vencidos = soportes.consultarVencidos(maximoPorCorrida).stream()
                .limit(maximoPorCorrida)
                .toList();
        final Set<UUID> intentados = new HashSet<>();
        int depurados = 0;
        int fallidos = 0;
        for (final SoporteBorradorVencido vencido : vencidos) {
            if (depurar(vencido, intentados)) {
                depurados++;
            } else {
                fallidos++;
            }
        }
        final List<SoporteHuerfanoPendiente> pendientes = consultarPendientes(intentados);
        int borrados = 0;
        for (final SoporteHuerfanoPendiente pendiente : pendientes) {
            if (reintentarBorrado(pendiente.idArchivoSoporte())) {
                borrados++;
            }
        }
        return new Resultado(vencidos.size(), depurados, fallidos, pendientes.size(), borrados, pendientes.size() - borrados);
    }

    private boolean depurar(final SoporteBorradorVencido vencido, final Set<UUID> intentados) {
        final UUID id = vencido.idArchivoSoporte();
        try {
            soportes.marcarHuerfano(id);
        } catch (final RuntimeException exception) {
            LOGGER.warn("No fue posible marcar huerfano el soporte borrador {}; no se borra el objeto: {}", id,
                    exception.getClass().getSimpleName());
            return false;
        }
        intentados.add(id);
        return reintentarBorrado(id);
    }

    /** Huerfanos pendientes de borrado que no se intentaron ya en esta pasada; un fallo de la consulta no tumba la pasada. */
    private List<SoporteHuerfanoPendiente> consultarPendientes(final Set<UUID> intentados) {
        try {
            return huerfanos.consultarPendientesBorrado(maximoPorCorrida).stream()
                    .filter(pendiente -> !intentados.contains(pendiente.idArchivoSoporte()))
                    .limit(maximoPorCorrida)
                    .toList();
        } catch (final RuntimeException exception) {
            LOGGER.warn("No fue posible consultar los soportes huerfanos pendientes de borrado; se reintenta en la siguiente pasada: {}",
                    exception.getClass().getSimpleName());
            return List.of();
        }
    }

    /**
     * Borra el objeto (uno que ya no existe equivale a borrado) y registra el borrado en la BD. Si algo falla el soporte sigue siendo
     * huerfano sin marca, asi que la BD lo entrega de nuevo en la pasada siguiente.
     */
    private boolean reintentarBorrado(final UUID id) {
        try {
            borrarObjeto(id);
        } catch (final RuntimeException exception) {
            LOGGER.error("Soporte huerfano {}: el objeto {} no se pudo borrar de storage; se reintenta en la siguiente pasada: {}",
                    id, id, exception.getClass().getSimpleName());
            return false;
        }
        try {
            huerfanos.marcarObjetoBorrado(id);
            return true;
        } catch (final RuntimeException exception) {
            LOGGER.warn("Soporte huerfano {}: el objeto {} se borro pero no se pudo registrar el borrado en la BD; se reintenta en la siguiente pasada: {}",
                    id, id, exception.getClass().getSimpleName());
            return false;
        }
    }

    /** Un objeto que ya no existe equivale a borrado. */
    private void borrarObjeto(final UUID id) {
        try {
            almacenamiento.delete(id.toString());
        } catch (final ObjectNotFoundException yaNoExiste) {
            LOGGER.debug("El objeto del soporte {} ya no existia.", id);
        }
    }

    /** Sin puerto de huerfanos: no hay nada que reintentar ni que registrar. */
    private enum SinHuerfanosPendientes implements SoporteHuerfanoBorradoPort {
        INSTANCIA;

        @Override
        public List<SoporteHuerfanoPendiente> consultarPendientesBorrado(final int maximoRegistros) {
            return List.of();
        }

        @Override
        public void marcarObjetoBorrado(final UUID idArchivoSoporte) {
            // sin registro: el comportamiento anterior no marcaba el borrado
        }
    }
}
