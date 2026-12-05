package co.edu.uco.asistenciasuco.infrastructure.config.wiring;

import co.edu.uco.asistenciasuco.application.features.archivo.depurarsoportesborrador.usecase.DepurarSoportesBorradorUseCase;
import co.edu.uco.asistenciasuco.application.secondaryports.storage.FileStoragePort;
import co.edu.uco.asistenciasuco.application.secondaryports.storage.SoporteBorradorDepuracionPort;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Revision independiente DEUDA-001 P3: un maximo mal configurado se acota al rango 1..1000 y no tumba el arranque. */
class DepuracionSoportesBorradorWiringConfigurationTest {

    private final SoporteBorradorDepuracionPort soportes = mock(SoporteBorradorDepuracionPort.class);
    private final FileStoragePort almacenamiento = mock(FileStoragePort.class);
    private final DepuracionSoportesBorradorWiringConfiguration configuracion = new DepuracionSoportesBorradorWiringConfiguration();

    @ParameterizedTest
    @CsvSource({"0,1", "-5,1", "1,1", "200,200", "1000,1000", "1001,1000", "50000,1000"})
    void acota_el_maximo_por_corrida_al_rango_permitido(final int configurado, final int efectivo) {
        when(soportes.consultarVencidos(efectivo)).thenReturn(List.of());

        final DepurarSoportesBorradorUseCase useCase = assertDoesNotThrow(
                () -> configuracion.depurarSoportesBorradorUseCase(soportes, almacenamiento, configurado));
        useCase.execute();

        verify(soportes).consultarVencidos(efectivo);
    }
}
