package co.edu.uco.asistenciasuco.application.features.archivo.depurarsoportesborrador.usecase.impl;

import co.edu.uco.asistenciasuco.application.features.archivo.depurarsoportesborrador.usecase.DepurarSoportesBorradorUseCase;
import co.edu.uco.asistenciasuco.application.secondaryports.storage.FileStoragePort;
import co.edu.uco.asistenciasuco.application.secondaryports.storage.FileStoragePort.ObjectNotFoundException;
import co.edu.uco.asistenciasuco.application.secondaryports.storage.SoporteBorradorDepuracionPort;
import co.edu.uco.asistenciasuco.application.secondaryports.storage.SoporteBorradorDepuracionPort.SoporteBorradorVencido;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Objects;

/**
 * Depuracion de soportes en borrador que nunca se adjuntaron a una solicitud. El plazo (ARCHIVO/DIAS_DEPURACION_BORRADOR) lo aplica
 * la base de datos al consultar los vencidos; aqui, por cada uno y hasta el maximo por corrida, se borra el objeto de storage (siempre,
 * sin consultar antes si existe) y SOLO despues se marca la fila huerfana. Si el borrado falla, la fila no se marca y se reintenta en
 * la siguiente pasada; un fallo en un soporte no detiene a los demas.
 */
public final class DepurarSoportesBorradorUseCaseImpl implements DepurarSoportesBorradorUseCase {

    static final int MAXIMO_PERMITIDO_POR_CORRIDA = 1000;
    private static final Logger LOGGER = LoggerFactory.getLogger(DepurarSoportesBorradorUseCaseImpl.class);

    private final SoporteBorradorDepuracionPort soportes;
    private final FileStoragePort almacenamiento;
    private final int maximoPorCorrida;

    public DepurarSoportesBorradorUseCaseImpl(
            final SoporteBorradorDepuracionPort soportes,
            final FileStoragePort almacenamiento,
            final int maximoPorCorrida
    ) {
        this.soportes = Objects.requireNonNull(soportes, "SoporteBorradorDepuracionPort es obligatorio.");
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
        int depurados = 0;
        int fallidos = 0;
        for (final SoporteBorradorVencido vencido : vencidos) {
            if (depurar(vencido)) {
                depurados++;
            } else {
                fallidos++;
            }
        }
        return new Resultado(vencidos.size(), depurados, fallidos);
    }

    private boolean depurar(final SoporteBorradorVencido vencido) {
        try {
            borrarObjeto(vencido);
            soportes.marcarHuerfano(vencido.idArchivoSoporte());
            return true;
        } catch (final RuntimeException exception) {
            LOGGER.warn("No fue posible depurar el soporte borrador {}: {}", vencido.idArchivoSoporte(),
                    exception.getClass().getSimpleName());
            return false;
        }
    }

    /** Un objeto que ya no existe equivale a borrado: la fila se marca igual. */
    private void borrarObjeto(final SoporteBorradorVencido vencido) {
        try {
            almacenamiento.delete(vencido.idArchivoSoporte().toString());
        } catch (final ObjectNotFoundException yaNoExiste) {
            LOGGER.debug("El objeto del soporte borrador {} ya no existia.", vencido.idArchivoSoporte());
        }
    }
}
