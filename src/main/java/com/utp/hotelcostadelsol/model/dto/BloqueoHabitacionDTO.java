package com.utp.hotelcostadelsol.model.dto;

import com.utp.hotelcostadelsol.model.FormatoFecha;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * DTO para representar bloqueos programados por intervalo de fechas sobre una habitacion (RI02 / CU08).
 */
public class BloqueoHabitacionDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Integer idBloqueo;
    private Integer idHabitacion;
    private String numeroHabitacion;
    private LocalDate fechaInicio;
    private LocalDate fechaFin;
    private String motivo;
    private boolean activo = true;
    private Integer idUsuarioRegistro;
    private LocalDateTime fechaRegistro;

    public BloqueoHabitacionDTO() {
        this.activo = true;
        this.fechaRegistro = LocalDateTime.now();
    }

    public BloqueoHabitacionDTO(Integer idBloqueo, Integer idHabitacion, String numeroHabitacion,
                                LocalDate fechaInicio, LocalDate fechaFin, String motivo,
                                boolean activo, Integer idUsuarioRegistro, LocalDateTime fechaRegistro) {
        this.idBloqueo = idBloqueo;
        this.idHabitacion = idHabitacion;
        this.numeroHabitacion = numeroHabitacion;
        this.fechaInicio = fechaInicio;
        this.fechaFin = fechaFin;
        this.motivo = motivo;
        this.activo = activo;
        this.idUsuarioRegistro = idUsuarioRegistro;
        this.fechaRegistro = fechaRegistro != null ? fechaRegistro : LocalDateTime.now();
    }

    public Integer getIdBloqueo() { return idBloqueo; }
    public void setIdBloqueo(Integer idBloqueo) { this.idBloqueo = idBloqueo; }
    public Integer getIdHabitacion() { return idHabitacion; }
    public void setIdHabitacion(Integer idHabitacion) { this.idHabitacion = idHabitacion; }
    public String getNumeroHabitacion() { return numeroHabitacion; }
    public void setNumeroHabitacion(String numeroHabitacion) { this.numeroHabitacion = numeroHabitacion; }
    public LocalDate getFechaInicio() { return fechaInicio; }
    public void setFechaInicio(LocalDate fechaInicio) { this.fechaInicio = fechaInicio; }
    public LocalDate getFechaFin() { return fechaFin; }
    public void setFechaFin(LocalDate fechaFin) { this.fechaFin = fechaFin; }
    /** Fechas del bloqueo como dia/mes/año, para mostrarlas en pantalla. */
    public String getFechaInicioFormateada() { return FormatoFecha.corta(fechaInicio); }
    public String getFechaFinFormateada() { return FormatoFecha.corta(fechaFin); }
    public String getMotivo() { return motivo; }
    public void setMotivo(String motivo) { this.motivo = motivo; }
    public boolean isActivo() { return activo; }
    public void setActivo(boolean activo) { this.activo = activo; }
    public Integer getIdUsuarioRegistro() { return idUsuarioRegistro; }
    public void setIdUsuarioRegistro(Integer idUsuarioRegistro) { this.idUsuarioRegistro = idUsuarioRegistro; }
    public LocalDateTime getFechaRegistro() { return fechaRegistro; }
    public void setFechaRegistro(LocalDateTime fechaRegistro) { this.fechaRegistro = fechaRegistro; }
}
