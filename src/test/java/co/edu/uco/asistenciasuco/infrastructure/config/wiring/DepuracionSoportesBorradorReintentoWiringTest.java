package co.edu.uco.asistenciasuco.infrastructure.config.wiring;

import co.edu.uco.asistenciasuco.application.features.archivo.depurarsoportesborrador.usecase.DepurarSoportesBorradorUseCase;
import co.edu.uco.asistenciasuco.application.secondaryports.storage.FileStoragePort;
import co.edu.uco.asistenciasuco.application.secondaryports.storage.SoporteBorradorDepuracionPort;
import co.edu.uco.asistenciasuco.application.secondaryports.storage.SoporteHuerfanoBorradoPort;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** DEUDA-002 C (TD-130): la composicion entrega el puerto de huerfanos al caso de uso y acota el maximo igual para el reintento. */
class DepuracionSoportesBorradorReintentoWiringTest {

    private final SoporteBorradorDepuracionPort soportes = mock(SoporteBorradorDepuracionPort.class);
    private final SoporteHuerfanoBorradoPort huerfanos = mock(SoporteHuerfanoBorradoPort.class);
    private final FileStoragePort almacenamiento = mock(FileStoragePort.class);
    private final DepuracionSoportesBorradorWiringConfiguration configuracion = new DepuracionSoportesBorradorWiringConfiguration();

    @ParameterizedTest
    @CsvSource({"0,1", "200,200", "1001,1000"})
    void el_caso_de_uso_consulta_los_pendientes_con_el_maximo_acotado(final int configurado, final int efectivo) {
        when(soportes.consultarVencidos(efectivo)).thenReturn(List.of());
        when(huerfanos.consultarPendientesBorrado(efectivo)).thenReturn(List.of());

        final DepurarSoportesBorradorUseCase useCase = assertDoesNotThrow(
                () -> configuracion.depurarSoportesBorradorUseCase(soportes, huerfanos, almacenamiento, configurado));
        useCase.execute();

        verify(huerfanos).consultarPendientesBorrado(efectivo);
    }
}
