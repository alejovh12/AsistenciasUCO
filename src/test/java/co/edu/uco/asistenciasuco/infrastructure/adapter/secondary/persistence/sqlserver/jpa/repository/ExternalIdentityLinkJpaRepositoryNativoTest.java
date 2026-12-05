package co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.jpa.repository;

import co.edu.uco.asistenciasuco.application.exception.business.ConflictException;
import co.edu.uco.asistenciasuco.crosscutting.exception.catalog.CommonErrorCode;
import co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.support.procedure.JpaProcedureExecutor;
import jakarta.persistence.EntityManager;
import jakarta.persistence.TypedQuery;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.Mockito.RETURNS_SELF;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** TD-007, revision: un conflicto de origen nativo no es el conflicto de negocio LINK_CONFLICT; se propaga como fallo tecnico. */
class ExternalIdentityLinkJpaRepositoryNativoTest {

    private final EntityManager manager = mock(EntityManager.class);
    private final JpaProcedureExecutor executor = mock(JpaProcedureExecutor.class);
    private final ExternalIdentityLinkJpaRepository repository = new ExternalIdentityLinkJpaRepository(manager, executor);

    @Test
    @SuppressWarnings("unchecked")
    void el_conflicto_de_origen_nativo_se_propaga_sin_convertirse_en_link_conflict() {
        final TypedQuery<Object[]> query = mock(TypedQuery.class, RETURNS_SELF);
        when(query.getResultList()).thenReturn(List.of());
        when(manager.createQuery(ExternalIdentityLinkJpaRepository.HQL_VINCULO, Object[].class)).thenReturn(query);
        final ConflictException nativo = new ConflictException(CommonErrorCode.ERR_DB_CONFLICTO_NATIVO);
        doThrow(nativo).when(executor).execute(any(), any(), anyMap(), any());

        assertSame(nativo, assertThrows(ConflictException.class,
                () -> repository.link("iss", "sub", UUID.randomUUID(), "p@uco.edu.co")));
    }
}
