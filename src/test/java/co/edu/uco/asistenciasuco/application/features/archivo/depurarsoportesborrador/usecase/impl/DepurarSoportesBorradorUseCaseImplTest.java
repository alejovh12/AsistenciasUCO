package co.edu.uco.asistenciasuco.application.features.archivo.depurarsoportesborrador.usecase.impl;

import co.edu.uco.asistenciasuco.application.features.archivo.depurarsoportesborrador.primaryports.DepurarSoportesBorradorInputPort.Resultado;
import co.edu.uco.asistenciasuco.application.secondaryports.storage.FileStoragePort;
import co.edu.uco.asistenciasuco.application.secondaryports.storage.FileStoragePort.ObjectNotFoundException;
import co.edu.uco.asistenciasuco.application.secondaryports.storage.FileStoragePort.StorageUnavailableException;
import co.edu.uco.asistenciasuco.application.secondaryports.storage.SoporteArchivoMetadataPort.SoporteMetadataRechazadaException;
import co.edu.uco.asistenciasuco.application.secondaryports.storage.SoporteBorradorDepuracionPort;
import co.edu.uco.asistenciasuco.application.secondaryports.storage.SoporteBorradorDepuracionPort.SoporteBorradorVencido;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

/**
 * DEUDA-001 P3 (TD-CULM001-D-04, PLAN 2.2): depuracion de soportes en borrador. Una pasada pide los vencidos a la BD (el plazo de
 * 7 dias lo aplica {@code usp_consultar_soportes_borrador_vencidos} con el parametro ARCHIVO/DIAS_DEPURACION_BORRADOR), borra el
 * marca la fila huerfana (la BD revalida con UPDLOCK que siga sin solicitud) y SOLO si la marca tuvo exito borra el objeto
 * {@code soportes/<id>} (el adaptador de storage deriva la clave de {@code fileId}). El borrado se llama siempre, sin consultar
 * antes {@code exists}. Revision independiente: marcar primero evita borrar bytes de un soporte que se adjunto en la carrera.
 */
class DepurarSoportesBorradorUseCaseImplTest {

    private static final int MAXIMO = 50;
    private static final UUID A = UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa");
    private static final UUID B = UUID.fromString("bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb");
    private static final UUID C = UUID.fromString("cccccccc-cccc-cccc-cccc-cccccccccccc");

    private final SoporteBorradorDepuracionPort soportes = mock(SoporteBorradorDepuracionPort.class);
    private final FileStoragePort almacenamiento = mock(FileStoragePort.class);
    private final DepurarSoportesBorradorUseCaseImpl useCase = new DepurarSoportesBorradorUseCaseImpl(soportes, almacenamiento, MAXIMO);

    private static SoporteBorradorVencido vencido(final UUID id) {
        return new SoporteBorradorVencido(id, UUID.randomUUID(), Instant.parse("2026-11-20T10:00:00Z"));
    }

    @Test
    void pide_los_vencidos_con_el_maximo_por_corrida() {
        when(soportes.consultarVencidos(MAXIMO)).thenReturn(List.of());

        final Resultado resultado = useCase.execute();

        verify(soportes).consultarVencidos(MAXIMO);
        verifyNoInteractions(almacenamiento);
        verify(soportes, never()).marcarHuerfano(any());
        assertEquals(new Resultado(0, 0, 0), resultado);
    }

    @Test
    void marca_y_luego_borra_el_objeto_de_cada_vencido() {
        when(soportes.consultarVencidos(MAXIMO)).thenReturn(List.of(vencido(A), vencido(B)));

        final Resultado resultado = useCase.execute();

        final InOrder orden = inOrder(almacenamiento, soportes);
        orden.verify(soportes).marcarHuerfano(A);
        orden.verify(almacenamiento).delete(A.toString());
        orden.verify(soportes).marcarHuerfano(B);
        orden.verify(almacenamiento).delete(B.toString());
        assertEquals(new Resultado(2, 2, 0), resultado);
    }

    @Test
    void si_el_borrado_falla_tras_marcar_cuenta_el_fallo_y_sigue_con_el_siguiente() {
        when(soportes.consultarVencidos(MAXIMO)).thenReturn(List.of(vencido(A), vencido(B), vencido(C)));
        doThrow(new StorageUnavailableException("minio caido", new RuntimeException())).when(almacenamiento).delete(B.toString());

        final Resultado resultado = useCase.execute();

        verify(soportes).marcarHuerfano(A);
        verify(soportes).marcarHuerfano(B);
        verify(soportes).marcarHuerfano(C);
        verify(almacenamiento).delete(A.toString());
        verify(almacenamiento).delete(C.toString());
        assertEquals(new Resultado(3, 2, 1), resultado);
    }

    @Test
    void si_el_objeto_ya_no_existe_marca_igual() {
        when(soportes.consultarVencidos(MAXIMO)).thenReturn(List.of(vencido(A)));
        doThrow(new ObjectNotFoundException(A.toString())).when(almacenamiento).delete(A.toString());

        final Resultado resultado = useCase.execute();

        verify(soportes).marcarHuerfano(A);
        assertEquals(new Resultado(1, 1, 0), resultado);
    }

    @Test
    void si_marcar_falla_cuenta_el_fallo_y_sigue_con_el_siguiente() {
        when(soportes.consultarVencidos(MAXIMO)).thenReturn(List.of(vencido(A), vencido(B)));
        doThrow(new SoporteMetadataRechazadaException("ARC_007", new RuntimeException())).when(soportes).marcarHuerfano(A);

        final Resultado resultado = useCase.execute();

        verify(almacenamiento, never()).delete(A.toString());
        verify(almacenamiento).delete(B.toString());
        verify(soportes).marcarHuerfano(B);
        assertEquals(new Resultado(2, 1, 1), resultado);
    }

    @Test
    void si_la_marca_se_rechaza_nunca_borra_el_objeto_aunque_sea_el_unico() {
        when(soportes.consultarVencidos(MAXIMO)).thenReturn(List.of(vencido(A)));
        doThrow(new SoporteMetadataRechazadaException("ARC_007", new RuntimeException())).when(soportes).marcarHuerfano(A);

        final Resultado resultado = useCase.execute();

        verifyNoInteractions(almacenamiento);
        assertEquals(new Resultado(1, 0, 1), resultado);
    }

    @Test
    void respeta_el_maximo_por_corrida_aunque_el_puerto_devuelva_mas() {
        final List<SoporteBorradorVencido> exceso = IntStream.range(0, MAXIMO + 5).mapToObj(i -> vencido(UUID.randomUUID())).toList();
        when(soportes.consultarVencidos(MAXIMO)).thenReturn(exceso);

        final Resultado resultado = useCase.execute();

        verify(almacenamiento, times(MAXIMO)).delete(any());
        verify(soportes, times(MAXIMO)).marcarHuerfano(any());
        assertEquals(new Resultado(MAXIMO, MAXIMO, 0), resultado);
    }

    @Test
    void una_sola_consulta_por_corrida() {
        when(soportes.consultarVencidos(anyInt())).thenReturn(List.of(vencido(A)));

        useCase.execute();

        verify(soportes, times(1)).consultarVencidos(anyInt());
        verify(soportes).marcarHuerfano(A);
        verifyNoMoreInteractions(soportes);
    }

    @Test
    void valida_sus_argumentos() {
        assertThrows(NullPointerException.class, () -> new DepurarSoportesBorradorUseCaseImpl(null, almacenamiento, MAXIMO));
        assertThrows(NullPointerException.class, () -> new DepurarSoportesBorradorUseCaseImpl(soportes, null, MAXIMO));
        assertThrows(IllegalArgumentException.class, () -> new DepurarSoportesBorradorUseCaseImpl(soportes, almacenamiento, 0));
        assertThrows(IllegalArgumentException.class, () -> new DepurarSoportesBorradorUseCaseImpl(soportes, almacenamiento, 1001));
    }
}
