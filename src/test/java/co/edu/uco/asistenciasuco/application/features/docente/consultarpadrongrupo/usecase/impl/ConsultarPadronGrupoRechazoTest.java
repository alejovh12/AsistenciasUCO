package co.edu.uco.asistenciasuco.application.features.docente.consultarpadrongrupo.usecase.impl;

import co.edu.uco.asistenciasuco.application.exception.business.ForbiddenException;
import co.edu.uco.asistenciasuco.application.exception.catalog.MensajeUsuarioErrorCode;
import co.edu.uco.asistenciasuco.application.features.docente.consultarpadrongrupo.usecase.domain.ConsultarPadronGrupoDomain;
import co.edu.uco.asistenciasuco.application.secondaryports.repository.PadronGrupoQueryPort;
import co.edu.uco.asistenciasuco.application.secondaryports.security.InstitutionalScopePort;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** E2E F7: el rechazo del padron nombra la titularidad solo al docente; al coordinador se le da el rechazo de acceso al grupo. */
class ConsultarPadronGrupoRechazoTest {

    private final InstitutionalScopePort scope = mock(InstitutionalScopePort.class);
    private final ConsultarPadronGrupoUseCaseImpl useCase = new ConsultarPadronGrupoUseCaseImpl(scope, mock(PadronGrupoQueryPort.class));
    private final UUID usuario = UUID.randomUUID();
    private final UUID grupo = UUID.randomUUID();
    private final ConsultarPadronGrupoDomain domain = new ConsultarPadronGrupoDomain(grupo, usuario, 1, 10, null);

    @Test
    void un_coordinador_con_un_grupo_de_otro_programa_recibe_el_rechazo_de_acceso_al_grupo() {
        when(scope.findDocenteIdByUsuario(usuario)).thenReturn(Optional.empty());
        when(scope.findCoordinadorIdByUsuario(usuario)).thenReturn(Optional.of(UUID.randomUUID()));
        when(scope.canCoordinadorAccessGrupo(usuario, grupo)).thenReturn(false);

        final ForbiddenException error = assertThrows(ForbiddenException.class, () -> useCase.execute(domain));

        assertEquals(MensajeUsuarioErrorCode.ACC_APP_017, error.getErrorDefinition().orElseThrow());
    }

    @Test
    void un_docente_sin_titularidad_conserva_el_texto_de_titularidad() {
        when(scope.findDocenteIdByUsuario(usuario)).thenReturn(Optional.of(UUID.randomUUID()));
        when(scope.canDocenteAccessGrupo(usuario, grupo)).thenReturn(false);

        final ForbiddenException error = assertThrows(ForbiddenException.class, () -> useCase.execute(domain));

        assertEquals(MensajeUsuarioErrorCode.ACC_APP_001, error.getErrorDefinition().orElseThrow());
    }
}
