package co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.asistencia.request;

import java.util.List;
import java.util.UUID;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class SolicitarRevisionAsistenciaRequest {

    private UUID sesionId;
    private UUID sesion;
    /** PC (puntos de control): toma que se reclama; opcional. Con toma se radica por toma (v4); sin toma, el reclamo de la sesion (legado). */
    private UUID tomaId;
    @NotBlank(message = "La categoría es obligatoria.")
    private String categoria;
    private String justificacion;
    private String motivo;
    /** Legado (una version): equivale a {@code soporteArchivoIds} con un solo elemento. No se admite junto con {@code soporteArchivoIds}. */
    private UUID soporteArchivoId;
    /** CULM-001 D.2 (CONTRACT D 3.3): fileId de 0 a N soportes ya subidos, en el orden de adjuncion. */
    private List<UUID> soporteArchivoIds;
    /** Legacy (DEPRECATED): se acepta por compatibilidad de forma pero NUNCA se usa como fuente de verdad. */
    private String soporteNombre;
    /** Legacy (DEPRECATED): ver soporteNombre. */
    private String soporteUrl;

    public UUID getSesionId() {
        return sesionId == null ? sesion : sesionId;
    }

    public void setSesionId(final UUID sesionId) {
        this.sesionId = sesionId;
    }

    public UUID getTomaId() {
        return tomaId;
    }

    public void setTomaId(final UUID tomaId) {
        this.tomaId = tomaId;
    }

    public void setSesion(final UUID sesion) {
        this.sesion = sesion;
    }

    public String getCategoria() {
        return categoria;
    }

    public void setCategoria(final String categoria) {
        this.categoria = categoria;
    }

    /** ROL-06: la restriccion va en el getter porque {@code motivo} es el alias legado de {@code justificacion}. */
    @NotBlank(message = "La justificación es obligatoria.")
    @Size(min = 10, max = 300, message = "La justificación debe tener entre 10 y 300 caracteres.")
    public String getJustificacion() {
        return justificacion == null ? motivo : justificacion;
    }

    public void setJustificacion(final String justificacion) {
        this.justificacion = justificacion;
    }

    public String getMotivo() {
        return motivo;
    }

    public void setMotivo(final String motivo) {
        this.motivo = motivo;
    }

    public UUID getSoporteArchivoId() {
        return soporteArchivoId;
    }

    public void setSoporteArchivoId(final UUID soporteArchivoId) {
        this.soporteArchivoId = soporteArchivoId;
    }

    public List<UUID> getSoporteArchivoIds() {
        return soporteArchivoIds;
    }

    public void setSoporteArchivoIds(final List<UUID> soporteArchivoIds) {
        this.soporteArchivoIds = soporteArchivoIds;
    }

    public String getSoporteNombre() {
        return soporteNombre;
    }

    public void setSoporteNombre(final String soporteNombre) {
        this.soporteNombre = soporteNombre;
    }

    public String getSoporteUrl() {
        return soporteUrl;
    }

    public void setSoporteUrl(final String soporteUrl) {
        this.soporteUrl = soporteUrl;
    }
}
