package co.edu.uco.asistenciasuco.application.features.common.dto;

import java.util.List;

/**
 * PAG-SERVIDOR lote 5: una pagina de un listado que el servidor ya tiene completo en memoria (agregados acotados y cacheados,
 * como las comparativas de indicadores, cuyo SP es READ_QUERY_RESULTSET sin paginar por diseno). El navegador recibe solo la
 * pagina visible y el total, igual que con los SP paginados.
 *
 * @param elementos     filas de la pagina pedida (vacia si la pagina esta fuera de rango)
 * @param numeroPagina  pagina pedida (desde 1)
 * @param tamanoPagina  tamano de pagina pedido
 * @param totalElementos total de filas del listado completo
 */
public record PaginaEnMemoriaDTO<T>(List<T> elementos, int numeroPagina, int tamanoPagina, int totalElementos) {

    public PaginaEnMemoriaDTO {
        elementos = elementos == null ? List.of() : List.copyOf(elementos);
    }

    /** Corta la pagina {@code pagina} de tamano {@code tamano} (ambos ya validados, mayores que 0) del listado completo. */
    public static <T> PaginaEnMemoriaDTO<T> de(final List<T> todos, final int pagina, final int tamano) {
        final List<T> lista = todos == null ? List.of() : todos;
        final long desde = (long) (pagina - 1) * tamano;
        final List<T> filas = desde >= lista.size()
                ? List.of()
                : lista.subList((int) desde, (int) Math.min(lista.size(), desde + tamano));
        return new PaginaEnMemoriaDTO<>(filas, pagina, tamano, lista.size());
    }
}
