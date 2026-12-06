package co.edu.uco.asistenciasuco.infrastructure.adapter.secondary.persistence.sqlserver.jpa.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import org.hibernate.annotations.JdbcType;
import org.hibernate.type.descriptor.jdbc.LocalDateTimeJdbcType;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Fila de resultado de {@code dbo.usp_consultar_soportes_borrador_vencidos}. No es una tabla ni una vista: solo da un tipo a las
 * columnas del resultset. El instante UTC se lee como {@link LocalDateTime} para conservar los 7 decimales de {@code DATETIME2(7)}.
 */
@Entity
public class SpSoporteBorradorVencidoEntity {
    @Id @Column(name = "idArchivoSoporte") private UUID idArchivoSoporte;
    @Column(name = "usuarioPropietario") private UUID usuarioPropietario;
    @JdbcType(LocalDateTimeJdbcType.class)
    @Column(name = "fechaRegistroUtc") private LocalDateTime fechaRegistroUtc;

    protected SpSoporteBorradorVencidoEntity() { }

    public UUID idArchivoSoporte() { return idArchivoSoporte; }
    public UUID usuarioPropietario() { return usuarioPropietario; }
    public LocalDateTime fechaRegistroUtc() { return fechaRegistroUtc; }
}
