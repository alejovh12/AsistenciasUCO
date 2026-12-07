package co.edu.uco.asistenciasuco.application.features.admin;

import co.edu.uco.asistenciasuco.application.exception.validation.ValidationException;
import co.edu.uco.asistenciasuco.application.features.admin.common.CriteriosPaginaAdmin;
import co.edu.uco.asistenciasuco.application.features.admin.consultarareaspaginadas.primaryports.ConsultarAreasPaginadasInputPort;
import co.edu.uco.asistenciasuco.application.features.admin.consultarareaspaginadas.usecase.impl.ConsultarAreasPaginadasUseCaseImpl;
import co.edu.uco.asistenciasuco.application.features.admin.consultardecanospaginados.primaryports.ConsultarDecanosPaginadosInputPort;
import co.edu.uco.asistenciasuco.application.features.admin.consultardecanospaginados.usecase.impl.ConsultarDecanosPaginadosUseCaseImpl;
import co.edu.uco.asistenciasuco.application.features.admin.consultarfacultadespaginadas.primaryports.ConsultarFacultadesPaginadasInputPort;
import co.edu.uco.asistenciasuco.application.features.admin.consultarfacultadespaginadas.usecase.impl.ConsultarFacultadesPaginadasUseCaseImpl;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.AreaQueryPort;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.DecanoQueryPort;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.FacultadQueryPort;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.projection.AreaProjection;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.projection.DecanoProjection;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.projection.FacultadProjection;
import co.edu.uco.asistenciasuco.application.secondaryports.academic.projection.PaginaProjection;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** PAG-SERVIDOR lote 3: facultades, decanos y areas paginados en la base (casos de uso). */
class ListadosAdminPaginadosTest {

    private static final UUID ACTOR = UUID.randomUUID();
    private static final UUID ID = UUID.randomUUID();

    private final FacultadQueryPort facultadPort = mock(FacultadQueryPort.class);
    private final DecanoQueryPort decanoPort = mock(DecanoQueryPort.class);
    private final AreaQueryPort areaPort = mock(AreaQueryPort.class);

    @Test
    void facultades_pasa_los_filtros_normalizados_y_devuelve_el_item_de_la_lista_completa() {
        when(facultadPort.consultarFacultadesPaginadas(ACTOR, "inge", Boolean.TRUE, 2, 5)).thenReturn(new PaginaProjection<>(
                List.of(new FacultadProjection(ID, "Ingenieria", UUID.randomUUID(), "UCO", null, null, true, "SI", 4, 120)), 6));

        final var resultado = new ConsultarFacultadesPaginadasUseCaseImpl(facultadPort).execute(
                new ConsultarFacultadesPaginadasInputPort.Comando(ACTOR, "  inge ", Boolean.TRUE, 2, 5));

        assertEquals(6, resultado.totalElementos());
        assertEquals(2, resultado.numeroPagina());
        assertEquals(5, resultado.tamanoPagina());
        assertEquals("Ingenieria", resultado.elementos().getFirst().nombreFacultad());
        assertEquals(120, resultado.elementos().getFirst().totalEstudiantes());
    }

    @Test
    void decanos_usa_la_pagina_por_defecto_y_conserva_los_nombres_separados() {
        when(decanoPort.consultarDecanosPaginados(ACTOR, null, null, 1, 10)).thenReturn(new PaginaProjection<>(
                List.of(new DecanoProjection(ID, UUID.randomUUID(), "1017", "Ana Perez", null, null, true, "Ana", null, "Perez", null,
                        "ana@uco.edu.co", "CC")), 1));

        final var resultado = new ConsultarDecanosPaginadosUseCaseImpl(decanoPort).execute(
                new ConsultarDecanosPaginadosInputPort.Comando(ACTOR, " ", null, null, null));

        assertEquals(1, resultado.totalElementos());
        assertEquals(CriteriosPaginaAdmin.PAGINA_PREDETERMINADA, resultado.numeroPagina());
        assertEquals("Ana", resultado.elementos().getFirst().primerNombre());
        assertEquals("ana@uco.edu.co", resultado.elementos().getFirst().correo());
    }

    @Test
    void areas_sin_resultados_devuelve_pagina_vacia() {
        when(areaPort.consultarAreasPaginadas(ACTOR, "x", 1, 10)).thenReturn(new PaginaProjection<>(null, 0));

        final var resultado = new ConsultarAreasPaginadasUseCaseImpl(areaPort).execute(
                new ConsultarAreasPaginadasInputPort.Comando(ACTOR, "x", 1, 10));

        assertTrue(resultado.elementos().isEmpty());
        assertEquals(0, resultado.totalElementos());
    }

    @Test
    void areas_mapea_el_codigo_y_el_estado() {
        when(areaPort.consultarAreasPaginadas(ACTOR, null, 1, 10)).thenReturn(new PaginaProjection<>(
                List.of(new AreaProjection(ID, "ISW", "Software", true)), 1));

        final var resultado = new ConsultarAreasPaginadasUseCaseImpl(areaPort).execute(
                new ConsultarAreasPaginadasInputPort.Comando(ACTOR, null, 1, 10));

        assertEquals("ISW", resultado.elementos().getFirst().codigo());
        assertTrue(resultado.elementos().getFirst().activa());
    }

    @Test
    void el_usuario_es_obligatorio_y_los_criterios_se_normalizan() {
        assertThrows(ValidationException.class, () -> new ConsultarAreasPaginadasUseCaseImpl(areaPort).execute(null));
        assertThrows(ValidationException.class, () -> new ConsultarFacultadesPaginadasUseCaseImpl(facultadPort).execute(
                new ConsultarFacultadesPaginadasInputPort.Comando(null, null, null, 1, 10)));
        assertThrows(ValidationException.class, () -> new ConsultarDecanosPaginadosUseCaseImpl(decanoPort).execute(null));
        assertThrows(ValidationException.class, () -> new ConsultarFacultadesPaginadasUseCaseImpl(facultadPort).execute(null));
        final CriteriosPaginaAdmin criterios = CriteriosPaginaAdmin.of(ACTOR, "", null, null);
        assertNull(criterios.busqueda());
        assertEquals(CriteriosPaginaAdmin.TAMANO_PREDETERMINADO, criterios.tamano());
    }

    @Test
    void las_dependencias_son_obligatorias() {
        assertThrows(NullPointerException.class, () -> new ConsultarFacultadesPaginadasUseCaseImpl(null));
        assertThrows(NullPointerException.class, () -> new ConsultarDecanosPaginadosUseCaseImpl(null));
        assertThrows(NullPointerException.class, () -> new ConsultarAreasPaginadasUseCaseImpl(null));
    }
}
