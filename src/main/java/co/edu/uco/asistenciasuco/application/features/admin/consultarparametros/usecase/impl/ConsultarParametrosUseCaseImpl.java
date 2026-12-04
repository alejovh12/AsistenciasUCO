package co.edu.uco.asistenciasuco.application.features.admin.consultarparametros.usecase.impl;

import co.edu.uco.asistenciasuco.application.features.admin.consultarparametros.usecase.ConsultarParametrosUseCase;
import co.edu.uco.asistenciasuco.application.secondaryports.catalog.ParametroEdicionCapacidadPort;
import co.edu.uco.asistenciasuco.application.secondaryports.repository.ParametroAdminRepositoryPort;
import co.edu.uco.asistenciasuco.application.secondaryports.repository.ParametroAdminRepositoryPort.PaginaParametros;
import co.edu.uco.asistenciasuco.application.secondaryports.repository.ParametroAdminRepositoryPort.ParametroAdmin;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Objects;

/**
 * CULM-001 D.3: {@code usp_consultar_parametros_paginado}. Aqui solo se completan los valores por defecto; los limites de
 * pagina ({@code PAG_001}), el perfil y la institucion unica los valida la DB. E2E H-35: con un proveedor de parametros distinto de
 * la BD (Catalogo de Parametros, Azure) la edicion solo existe en ese catalogo, asi que todas las filas salen {@code esEditable=false}
 * (la vista de respaldo es de solo lectura); con la BD se conserva el valor de la DB.
 */
public final class ConsultarParametrosUseCaseImpl implements ConsultarParametrosUseCase {

    private final ParametroAdminRepositoryPort repositorio;
    private final ParametroEdicionCapacidadPort capacidad;

    public ConsultarParametrosUseCaseImpl(final ParametroAdminRepositoryPort repositorio, final ParametroEdicionCapacidadPort capacidad) {
        this.repositorio = Objects.requireNonNull(repositorio, "ParametroAdminRepositoryPort es obligatorio.");
        this.capacidad = Objects.requireNonNull(capacidad, "ParametroEdicionCapacidadPort es obligatorio.");
    }

    @Override
    public Resultado execute(final Comando comando) {
        Objects.requireNonNull(comando, "El comando para consultar parametros es obligatorio.");
        final int pagina = comando.pagina() == null ? PAGINA_POR_DEFECTO : comando.pagina();
        final int tamano = comando.tamano() == null ? TAMANO_POR_DEFECTO : comando.tamano();
        final boolean soloEditables = comando.soloEditables() == null || comando.soloEditables();
        final PaginaParametros resultado = repositorio.consultar(comando.usuarioEjecutor(), pagina, tamano, comando.grupo(),
                comando.texto(), soloEditables);
        final boolean admiteEdicion = capacidad.admiteEdicion();
        return new Resultado(resultado.elementos().stream().map(p -> mapear(p, admiteEdicion)).toList(),
                pagina, tamano, resultado.totalRegistros());
    }

    private static Parametro mapear(final ParametroAdmin p, final boolean admiteEdicion) {
        return new Parametro(p.id(), p.grupo(), p.clave(), p.valor(), p.valorDefecto(), p.tipoDato(), admiteEdicion && p.esEditable(),
                p.valorMinimo(), p.valorMaximo(), p.valoresPermitidos(), p.etiqueta(), p.descripcion(), p.unidad(),
                p.categoriaVisual(), p.orden(), instante(p.fechaModificacion()), instante(p.fechaUltimoCambioUtc()),
                p.nombreUltimoActor());
    }

    private static Instant instante(final LocalDateTime utc) {
        return utc == null ? null : utc.toInstant(ZoneOffset.UTC);
    }
}
