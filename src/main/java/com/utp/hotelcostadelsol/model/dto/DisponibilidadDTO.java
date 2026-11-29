package com.utp.hotelcostadelsol.model.dto;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * DTO para presentar opciones de disponibilidad por rango de fechas y capacidad.
 */
public class DisponibilidadDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Integer idHabitacion;
    private String numeroHabitacion;
    private int piso;
    private int idTipo;
    private String nombreTipo;
    private String descripcionTipo;
    private int capacidadMaxima;
    private BigDecimal precioPorNoche;
    private long noches;
    private BigDecimal importeTotal;
    private String imagenUrl;

    public DisponibilidadDTO() {
        this.precioPorNoche = BigDecimal.ZERO;
        this.importeTotal = BigDecimal.ZERO;
    }

    public DisponibilidadDTO(Integer idHabitacion, String numeroHabitacion, int piso, int idTipo,
                             String nombreTipo, String descripcionTipo, int capacidadMaxima,
                             BigDecimal precioPorNoche, long noches, BigDecimal importeTotal, String imagenUrl) {
        this.idHabitacion = idHabitacion;
        this.numeroHabitacion = numeroHabitacion;
        this.piso = piso;
        this.idTipo = idTipo;
        this.nombreTipo = nombreTipo;
        this.descripcionTipo = descripcionTipo;
        this.capacidadMaxima = capacidadMaxima;
        this.precioPorNoche = precioPorNoche != null ? precioPorNoche : BigDecimal.ZERO;
        this.noches = noches;
        this.importeTotal = importeTotal != null ? importeTotal : BigDecimal.ZERO;
        this.imagenUrl = imagenUrl;
    }

    public Integer getIdHabitacion() { return idHabitacion; }
    public void setIdHabitacion(Integer idHabitacion) { this.idHabitacion = idHabitacion; }
    public String getNumeroHabitacion() { return numeroHabitacion; }
    public void setNumeroHabitacion(String numeroHabitacion) { this.numeroHabitacion = numeroHabitacion; }
    public int getPiso() { return piso; }
    public void setPiso(int piso) { this.piso = piso; }
    public int getIdTipo() { return idTipo; }
    public void setIdTipo(int idTipo) { this.idTipo = idTipo; }
    public String getNombreTipo() { return nombreTipo; }
    public void setNombreTipo(String nombreTipo) { this.nombreTipo = nombreTipo; }
    public String getDescripcionTipo() { return descripcionTipo; }
    public void setDescripcionTipo(String descripcionTipo) { this.descripcionTipo = descripcionTipo; }
    public int getCapacidadMaxima() { return capacidadMaxima; }
    public void setCapacidadMaxima(int capacidadMaxima) { this.capacidadMaxima = capacidadMaxima; }
    public BigDecimal getPrecioPorNoche() { return precioPorNoche; }
    public void setPrecioPorNoche(BigDecimal precioPorNoche) { this.precioPorNoche = precioPorNoche; }
    public long getNoches() { return noches; }
    public void setNoches(long noches) { this.noches = noches; }
    public BigDecimal getImporteTotal() { return importeTotal; }
    public void setImporteTotal(BigDecimal importeTotal) { this.importeTotal = importeTotal; }
    public String getImagenUrl() { return imagenUrl; }
    public void setImagenUrl(String imagenUrl) { this.imagenUrl = imagenUrl; }
}
