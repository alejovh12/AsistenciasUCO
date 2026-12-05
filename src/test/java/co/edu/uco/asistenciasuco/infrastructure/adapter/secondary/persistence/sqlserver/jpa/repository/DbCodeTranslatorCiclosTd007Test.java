package co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.jpa.repository;

import co.edu.uco.asistenciasuco.application.exception.business.ForbiddenException;
import jakarta.persistence.PersistenceException;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

/** TD-007, revision: la busqueda del DBCODE en la cadena de causas se protege contra ciclos. */
class DbCodeTranslatorCiclosTd007Test {

    @Test
    void un_ciclo_de_causas_sin_codigo_devuelve_la_misma_excepcion_sin_colgar() {
        final PersistenceException a = new PersistenceException("a");
        final PersistenceException b = new PersistenceException("b");
        a.initCause(b);
        b.initCause(a);

        assertSame(a, assertTimeoutPreemptively(Duration.ofSeconds(5), () -> DbCodeTranslator.traducir(a)));
    }

    @Test
    void un_codigo_dentro_de_un_ciclo_se_encuentra() {
        final PersistenceException a = new PersistenceException("a");
        final PersistenceException b = new PersistenceException("DBCODE=SEC_001|x");
        a.initCause(b);
        b.initCause(a);

        assertInstanceOf(ForbiddenException.class, assertTimeoutPreemptively(Duration.ofSeconds(5), () -> DbCodeTranslator.traducir(a)));
    }
}
