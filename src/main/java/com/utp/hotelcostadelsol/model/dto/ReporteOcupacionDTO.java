package com.utp.hotelcostadelsol.model.dto;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * DTO con metricas de ocupacion por categoria de habitacion para un periodo consultado (CU12).
 */
public class ReporteOcupacionDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    private int idTipo;
    private String nombreTipo;
    private int totalHabitacionesActivas;
    private long nochesDisponibles;
    private long nochesOcupadas;
    private BigDecimal porcentajeOcupacion;
    private int reservasEnPeriodo;

    public ReporteOcupacionDTO() {
        this.porcentajeOcupacion = BigDecimal.ZERO;
    }

    public ReporteOcupacionDTO(int idTipo, String nombreTipo, int totalHabitacionesActivas,
                               long nochesDisponibles, long nochesOcupadas,
                               BigDecimal porcentajeOcupacion, int reservasEnPeriodo) {
        this.idTipo = idTipo;
        this.nombreTipo = nombreTipo;
        this.totalHabitacionesActivas = totalHabitacionesActivas;
        this.nochesDisponibles = nochesDisponibles;
        this.nochesOcupadas = nochesOcupadas;
        this.porcentajeOcupacion = porcentajeOcupacion != null ? porcentajeOcupacion : BigDecimal.ZERO;
        this.reservasEnPeriodo = reservasEnPeriodo;
    }

    public int getIdTipo() { return idTipo; }
    public void setIdTipo(int idTipo) { this.idTipo = idTipo; }
    public String getNombreTipo() { return nombreTipo; }
    public void setNombreTipo(String nombreTipo) { this.nombreTipo = nombreTipo; }
    public int getTotalHabitacionesActivas() { return totalHabitacionesActivas; }
    public void setTotalHabitacionesActivas(int totalHabitacionesActivas) { this.totalHabitacionesActivas = totalHabitacionesActivas; }
    public long getNochesDisponibles() { return nochesDisponibles; }
    public void setNochesDisponibles(long nochesDisponibles) { this.nochesDisponibles = nochesDisponibles; }
    public long getNochesOcupadas() { return nochesOcupadas; }
    public void setNochesOcupadas(long nochesOcupadas) { this.nochesOcupadas = nochesOcupadas; }
    public BigDecimal getPorcentajeOcupacion() { return porcentajeOcupacion; }
    public void setPorcentajeOcupacion(BigDecimal porcentajeOcupacion) { this.porcentajeOcupacion = porcentajeOcupacion; }
    public int getReservasEnPeriodo() { return reservasEnPeriodo; }
    public void setReservasEnPeriodo(int reservasEnPeriodo) { this.reservasEnPeriodo = reservasEnPeriodo; }
}
