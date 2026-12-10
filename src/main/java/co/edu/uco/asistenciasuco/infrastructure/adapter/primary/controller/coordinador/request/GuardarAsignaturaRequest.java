package co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.coordinador.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Max;
import co.edu.uco.asistenciasuco.infrastructure.adapter.primary.controller.validation.TextoSeguro;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public final class GuardarAsignaturaRequest {
    @Size(max = 50, message = "El código de la asignatura no puede superar 50 caracteres.")
    @TextoSeguro
    private String codigo;
    @Size(max = 50, message = "El nombre de la asignatura no puede superar 50 caracteres.")
    @TextoSeguro
    private String nombre;
    @Positive(message = "Los créditos deben ser un entero positivo.")
    @Max(value = 10, message = "Los créditos de la asignatura deben estar entre 1 y 10.")
    private Integer creditos;
    @Positive(message = "El número de semestre debe ser un entero positivo.")
    @NotNull(message = "El semestre de la asignatura es obligatorio.")
    private Integer semestreNumero;
    @Size(max = 50, message = "El nombre del área no puede superar 50 caracteres.")
    @NotBlank(message = "El área de conocimiento de la asignatura es obligatoria.")
    @TextoSeguro
    private String nombreArea;
    @Size(max = 50, message = "El nombre del componente no puede superar 50 caracteres.")
    @TextoSeguro
    private String nombreComponente;
    @Size(max = 3, message = "El código del carácter no puede superar 3 caracteres.")
    @TextoSeguro
    private String codigoCaracter;
    @NotNull(message = "Las horas semanales de la asignatura son obligatorias.")
    @Positive(message = "Las horas semanales deben ser un entero positivo.")
    private Integer horasSemanales;
    public String getCodigo() { return codigo; }
    public void setCodigo(final String codigo) { this.codigo = codigo; }
    public String getNombre() { return nombre; }
    public void setNombre(final String nombre) { this.nombre = nombre; }
    public Integer getCreditos() { return creditos; }
    public void setCreditos(final Integer creditos) { this.creditos = creditos; }
    public Integer getSemestreNumero() { return semestreNumero; }
    public void setSemestreNumero(final Integer semestreNumero) { this.semestreNumero = semestreNumero; }
    public String getNombreArea() { return nombreArea; }
    public void setNombreArea(final String nombreArea) { this.nombreArea = nombreArea; }
    public String getCodigoCaracter() { return codigoCaracter; }
    public void setCodigoCaracter(final String codigoCaracter) { this.codigoCaracter = codigoCaracter; }
    public Integer getHorasSemanales() { return horasSemanales; }
    public void setHorasSemanales(final Integer horasSemanales) { this.horasSemanales = horasSemanales; }
    public String getNombreComponente() { return nombreComponente; }
    public void setNombreComponente(final String nombreComponente) { this.nombreComponente = nombreComponente; }
}
