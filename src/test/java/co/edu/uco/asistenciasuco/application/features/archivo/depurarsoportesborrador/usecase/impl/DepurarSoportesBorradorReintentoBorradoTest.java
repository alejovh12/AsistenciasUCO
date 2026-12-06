package co.edu.uco.asistenciasuco.application.features.archivo.depurarsoportesborrador.usecase.impl;

import co.edu.uco.asistenciasuco.application.features.archivo.depurarsoportesborrador.primaryports.DepurarSoportesBorradorInputPort.Resultado;
import co.edu.uco.asistenciasuco.application.secondaryports.storage.FileStoragePort;
import co.edu.uco.asistenciasuco.application.secondaryports.storage.FileStoragePort.ObjectNotFoundException;
import co.edu.uco.asistenciasuco.application.secondaryports.storage.FileStoragePort.StorageUnavailableException;
import co.edu.uco.asistenciasuco.application.secondaryports.storage.SoporteArchivoMetadataPort.SoporteMetadataNoDisponibleException;
import co.edu.uco.asistenciasuco.application.secondaryports.storage.SoporteArchivoMetadataPort.SoporteMetadataRechazadaException;
import co.edu.uco.asistenciasuco.application.secondaryports.storage.SoporteBorradorDepuracionPort;
import co.edu.uco.asistenciasuco.application.secondaryports.storage.SoporteBorradorDepuracionPort.SoporteBorradorVencido;
import co.edu.uco.asistenciasuco.application.secondaryports.storage.SoporteHuerfanoBorradoPort;
import co.edu.uco.asistenciasuco.application.secondaryports.storage.SoporteHuerfanoBorradoPort.SoporteHuerfanoPendiente;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * DEUDA-002 C (TD-130): reintento del borrado del objeto de los soportes huerfanos. Cada pasada, ademas de depurar los borradores
 * vencidos (marcar huerfano, borrar el objeto y registrar el borrado en la BD), pide a la BD los huerfanos cuyo objeto sigue sin
 * confirmarse como borrado y reintenta: borra (un objeto inexistente cuenta como borrado) y SOLO entonces llama a la marca de la BD.
 * El fallo de un elemento nunca detiene a los demas.
 */
class DepurarSoportesBorradorReintentoBorradoTest {

    private static final int MAXIMO = 50;
    private static final UUID A = UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa");
    private static final UUID B = UUID.fromString("bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb");
    private static final UUID C = UUID.fromString("cccccccc-cccc-cccc-cccc-cccccccccccc");

    private final SoporteBorradorDepuracionPort soportes = mock(SoporteBorradorDepuracionPort.class);
    private final SoporteHuerfanoBorradoPort huerfanos = mock(SoporteHuerfanoBorradoPort.class);
    private final FileStoragePort almacenamiento = mock(FileStoragePort.class);
    private final DepurarSoportesBorradorUseCaseImpl useCase = new DepurarSoportesBorradorUseCaseImpl(soportes, huerfanos, almacenamiento, MAXIMO);

    private static SoporteBorradorVencido vencido(final UUID id) {
        return new SoporteBorradorVencido(id, UUID.randomUUID(), Instant.parse("2026-11-20T10:00:00Z"));
    }

    private static SoporteHuerfanoPendiente pendiente(final UUID id) {
        return new SoporteHuerfanoPendiente(id, UUID.randomUUID(), Instant.parse("2026-11-25T10:00:00Z"));
    }

    @Test
    void el_resultado_de_tres_valores_conserva_su_contrato_con_ceros_en_el_reintento() {
        assertEquals(new Resultado(1, 2, 3, 0, 0, 0), new Resultado(1, 2, 3));
    }

    @Test
    void el_borrador_depurado_registra_el_borrado_del_objeto_en_la_bd_despues_de_borrarlo() {
        when(soportes.consultarVencidos(MAXIMO)).thenReturn(List.of(vencido(A)));
        when(huerfanos.consultarPendientesBorrado(MAXIMO)).thenReturn(List.of());

        final Resultado resultado = useCase.execute();

        final InOrder orden = inOrder(soportes, almacenamiento, huerfanos);
        orden.verify(soportes).marcarHuerfano(A);
        orden.verify(almacenamiento).delete(A.toString());
        orden.verify(huerfanos).marcarObjetoBorrado(A);
        assertEquals(new Resultado(1, 1, 0, 0, 0, 0), resultado);
    }

    @Test
    void si_el_borrado_del_borrador_falla_no_registra_el_borrado_y_el_huerfano_se_reintenta_en_la_siguiente_pasada_no_en_esta() {
        when(soportes.consultarVencidos(MAXIMO)).thenReturn(List.of(vencido(A)));
        doThrow(new StorageUnavailableException("minio caido", new RuntimeException())).when(almacenamiento).delete(A.toString());
        when(huerfanos.consultarPendientesBorrado(MAXIMO)).thenReturn(List.of(pendiente(A)));

        final Resultado resultado = useCase.execute();

        verify(huerfanos, never()).marcarObjetoBorrado(any());
        verify(almacenamiento, times(1)).delete(A.toString());
        assertEquals(new Resultado(1, 0, 1, 0, 0, 0), resultado);
    }

    @Test
    void si_registrar_el_borrado_del_borrador_falla_cuenta_el_fallo_y_sigue_con_el_siguiente() {
        when(soportes.consultarVencidos(MAXIMO)).thenReturn(List.of(vencido(A), vencido(B)));
        when(huerfanos.consultarPendientesBorrado(MAXIMO)).thenReturn(List.of());
        doThrow(new SoporteMetadataNoDisponibleException("bd caida", new RuntimeException())).when(huerfanos).marcarObjetoBorrado(A);

        final Resultado resultado = useCase.execute();

        verify(almacenamiento).delete(B.toString());
        verify(huerfanos).marcarObjetoBorrado(B);
        assertEquals(new Resultado(2, 1, 1, 0, 0, 0), resultado);
    }

    @Test
    void reintenta_el_borrado_de_los_huerfanos_pendientes_y_luego_registra_el_borrado() {
        when(soportes.consultarVencidos(MAXIMO)).thenReturn(List.of());
        when(huerfanos.consultarPendientesBorrado(MAXIMO)).thenReturn(List.of(pendiente(A), pendiente(B)));

        final Resultado resultado = useCase.execute();

        final InOrder orden = inOrder(almacenamiento, huerfanos);
        orden.verify(almacenamiento).delete(A.toString());
        orden.verify(huerfanos).marcarObjetoBorrado(A);
        orden.verify(almacenamiento).delete(B.toString());
        orden.verify(huerfanos).marcarObjetoBorrado(B);
        verify(soportes, never()).marcarHuerfano(any());
        assertEquals(new Resultado(0, 0, 0, 2, 2, 0), resultado);
    }

    @Test
    void un_objeto_pendiente_que_ya_no_existe_se_registra_como_borrado() {
        when(soportes.consultarVencidos(MAXIMO)).thenReturn(List.of());
        when(huerfanos.consultarPendientesBorrado(MAXIMO)).thenReturn(List.of(pendiente(A)));
        doThrow(new ObjectNotFoundException(A.toString())).when(almacenamiento).delete(A.toString());

        final Resultado resultado = useCase.execute();

        verify(huerfanos).marcarObjetoBorrado(A);
        assertEquals(new Resultado(0, 0, 0, 1, 1, 0), resultado);
    }

    @Test
    void si_el_borrado_de_un_pendiente_falla_no_lo_registra_y_sigue_con_los_demas() {
        when(soportes.consultarVencidos(MAXIMO)).thenReturn(List.of());
        when(huerfanos.consultarPendientesBorrado(MAXIMO)).thenReturn(List.of(pendiente(A), pendiente(B), pendiente(C)));
        doThrow(new StorageUnavailableException("minio caido", new RuntimeException())).when(almacenamiento).delete(B.toString());

        final Resultado resultado = useCase.execute();

        verify(huerfanos).marcarObjetoBorrado(A);
        verify(huerfanos, never()).marcarObjetoBorrado(B);
        verify(huerfanos).marcarObjetoBorrado(C);
        assertEquals(new Resultado(0, 0, 0, 3, 2, 1), resultado);
    }

    @Test
    void si_registrar_el_borrado_de_un_pendiente_falla_cuenta_el_fallo_y_sigue() {
        when(soportes.consultarVencidos(MAXIMO)).thenReturn(List.of());
        when(huerfanos.consultarPendientesBorrado(MAXIMO)).thenReturn(List.of(pendiente(A), pendiente(B)));
        doThrow(new SoporteMetadataRechazadaException("ARC_008", new RuntimeException())).when(huerfanos).marcarObjetoBorrado(A);

        final Resultado resultado = useCase.execute();

        verify(huerfanos).marcarObjetoBorrado(B);
        assertEquals(new Resultado(0, 0, 0, 2, 1, 1), resultado);
    }

    @Test
    void si_la_consulta_de_pendientes_falla_la_pasada_conserva_lo_depurado_y_no_se_propaga() {
        when(soportes.consultarVencidos(MAXIMO)).thenReturn(List.of(vencido(A)));
        when(huerfanos.consultarPendientesBorrado(MAXIMO)).thenThrow(new SoporteMetadataNoDisponibleException("bd caida", new RuntimeException()));

        final Resultado resultado = useCase.execute();

        assertEquals(new Resultado(1, 1, 0, 0, 0, 0), resultado);
    }

    @Test
    void un_huerfano_cuyo_borrado_se_intento_en_esta_pasada_no_se_reintenta_en_la_misma() {
        when(soportes.consultarVencidos(MAXIMO)).thenReturn(List.of(vencido(A)));
        when(huerfanos.consultarPendientesBorrado(MAXIMO)).thenReturn(List.of(pendiente(A), pendiente(B)));

        final Resultado resultado = useCase.execute();

        verify(almacenamiento, times(1)).delete(A.toString());
        verify(almacenamiento, times(1)).delete(B.toString());
        assertEquals(new Resultado(1, 1, 0, 1, 1, 0), resultado);
    }

    @Test
    void respeta_el_maximo_por_corrida_en_los_pendientes_aunque_el_puerto_devuelva_mas() {
        when(soportes.consultarVencidos(MAXIMO)).thenReturn(List.of());
        final List<SoporteHuerfanoPendiente> exceso = IntStream.range(0, MAXIMO + 5).mapToObj(i -> pendiente(UUID.randomUUID())).toList();
        when(huerfanos.consultarPendientesBorrado(MAXIMO)).thenReturn(exceso);

        final Resultado resultado = useCase.execute();

        verify(almacenamiento, times(MAXIMO)).delete(any());
        assertEquals(new Resultado(0, 0, 0, MAXIMO, MAXIMO, 0), resultado);
    }

    @Test
    void sin_el_puerto_de_huerfanos_se_conserva_el_comportamiento_anterior() {
        final DepurarSoportesBorradorUseCaseImpl sinReintento = new DepurarSoportesBorradorUseCaseImpl(soportes, almacenamiento, MAXIMO);
        when(soportes.consultarVencidos(MAXIMO)).thenReturn(List.of(vencido(A)));

        final Resultado resultado = sinReintento.execute();

        verify(almacenamiento).delete(A.toString());
        assertEquals(new Resultado(1, 1, 0), resultado);
    }

    @Test
    void valida_el_puerto_de_huerfanos() {
        assertThrows(NullPointerException.class, () -> new DepurarSoportesBorradorUseCaseImpl(soportes, null, almacenamiento, MAXIMO));
        assertThrows(NullPointerException.class, () -> new DepurarSoportesBorradorUseCaseImpl(null, huerfanos, almacenamiento, MAXIMO));
        assertThrows(NullPointerException.class, () -> new DepurarSoportesBorradorUseCaseImpl(soportes, huerfanos, null, MAXIMO));
        assertThrows(IllegalArgumentException.class, () -> new DepurarSoportesBorradorUseCaseImpl(soportes, huerfanos, almacenamiento, 0));
    }
}
