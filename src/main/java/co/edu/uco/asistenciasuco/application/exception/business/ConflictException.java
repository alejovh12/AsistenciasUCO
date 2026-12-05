package co.edu.uco.asistenciasuco.application.exception.business;

import co.edu.uco.asistenciasuco.crosscutting.exception.ErrorDefinition;
import co.edu.uco.asistenciasuco.crosscutting.exception.catalog.CommonErrorCode;

public final class ConflictException extends BusinessException {

    private static final long serialVersionUID = 1L;

    public ConflictException(final String message) {
        super(CommonErrorCode.CONFLICT, message);
    }

    public ConflictException(final ErrorDefinition errorDefinition) {
        super(errorDefinition);
    }

    public ConflictException(final ErrorDefinition errorDefinition, final String technicalMessage) {
        super(errorDefinition, technicalMessage);
    }

    public ConflictException(final String code, final String message) {
        super(code, message);
    }

    /**
     * TD-007: el conflicto lo produjo un error nativo de SQL Server (2627, 2601, 547) y no un rechazo de negocio con su DBCODE; los
     * adaptadores que esperan un conflicto de negocio concreto no deben tratarlo como tal.
     */
    public boolean esDeOrigenNativo() {
        return CommonErrorCode.ERR_DB_CONFLICTO_NATIVO.code().equals(getCode());
    }
}
