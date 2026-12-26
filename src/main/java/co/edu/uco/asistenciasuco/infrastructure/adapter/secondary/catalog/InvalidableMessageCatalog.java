package co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.catalog;

/**
 * PB-02: proveedor de mensajes con cache en memoria que puede invalidarse. Cuando un aviso externo cambia un texto,
 * {@code CatalogInvalidationPort} lo invalida para que la siguiente lectura vea el texto nuevo.
 */
public interface InvalidableMessageCatalog {

    void invalidateMessage(String code);

    void invalidateAll();
}
