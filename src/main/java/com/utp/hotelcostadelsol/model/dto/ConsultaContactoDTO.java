package com.utp.hotelcostadelsol.model.dto;

import java.io.Serializable;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * DTO que representa una consulta o solicitud de cotizacion enviada desde Contacto.
 */
public class ConsultaContactoDTO implements Serializable {
    private static final long serialVersionUID = 1L;
    private static final DateTimeFormatter FORMATO_FECHA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private Integer idConsulta;
    private String nombreCompleto;
    private String email;
    private String telefono;
    private Integer idTipoHabitacion;
    private String nombreTipoHabitacion;
    private Integer idPaquete;
    private String tituloPaquete;
    private LocalDate fechaCheckin;
    private LocalDate fechaCheckout;
    private Integer numeroHuespedes;
    private String mensaje;
    private String estado;
    private LocalDateTime fechaCreacion;

    public ConsultaContactoDTO() {
        this.numeroHuespedes = 1;
        this.estado = "PENDIENTE";
        this.fechaCreacion = LocalDateTime.now();
    }

    public ConsultaContactoDTO(Integer idConsulta, String nombreCompleto, String email, String telefono,
                               Integer idTipoHabitacion, String nombreTipoHabitacion,
                               Integer idPaquete, String tituloPaquete,
                               LocalDate fechaCheckin, LocalDate fechaCheckout,
                               Integer numeroHuespedes, String mensaje, String estado, LocalDateTime fechaCreacion) {
        this.idConsulta = idConsulta;
        this.nombreCompleto = nombreCompleto;
        this.email = email;
        this.telefono = telefono;
        this.idTipoHabitacion = idTipoHabitacion;
        this.nombreTipoHabitacion = nombreTipoHabitacion;
        this.idPaquete = idPaquete;
        this.tituloPaquete = tituloPaquete;
        this.fechaCheckin = fechaCheckin;
        this.fechaCheckout = fechaCheckout;
        this.numeroHuespedes = numeroHuespedes != null ? numeroHuespedes : 1;
        this.mensaje = mensaje;
        this.estado = estado != null ? estado : "PENDIENTE";
        this.fechaCreacion = fechaCreacion != null ? fechaCreacion : LocalDateTime.now();
    }

    public String getFechaCreacionFormateada() {
        return fechaCreacion != null ? fechaCreacion.format(FORMATO_FECHA_HORA) : "-";
    }

    public Integer getIdConsulta() { return idConsulta; }
    public void setIdConsulta(Integer idConsulta) { this.idConsulta = idConsulta; }
    public String getNombreCompleto() { return nombreCompleto; }
    public void setNombreCompleto(String nombreCompleto) { this.nombreCompleto = nombreCompleto; }
    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }
    public String getTelefono() { return telefono; }
    public void setTelefono(String telefono) { this.telefono = telefono; }
    public Integer getIdTipoHabitacion() { return idTipoHabitacion; }
    public void setIdTipoHabitacion(Integer idTipoHabitacion) { this.idTipoHabitacion = idTipoHabitacion; }
    public String getNombreTipoHabitacion() { return nombreTipoHabitacion; }
    public void setNombreTipoHabitacion(String nombreTipoHabitacion) { this.nombreTipoHabitacion = nombreTipoHabitacion; }
    public Integer getIdPaquete() { return idPaquete; }
    public void setIdPaquete(Integer idPaquete) { this.idPaquete = idPaquete; }
    public String getTituloPaquete() { return tituloPaquete; }
    public void setTituloPaquete(String tituloPaquete) { this.tituloPaquete = tituloPaquete; }
    public LocalDate getFechaCheckin() { return fechaCheckin; }
    public void setFechaCheckin(LocalDate fechaCheckin) { this.fechaCheckin = fechaCheckin; }
    public LocalDate getFechaCheckout() { return fechaCheckout; }
    public void setFechaCheckout(LocalDate fechaCheckout) { this.fechaCheckout = fechaCheckout; }
    public Integer getNumeroHuespedes() { return numeroHuespedes; }
    public void setNumeroHuespedes(Integer numeroHuespedes) { this.numeroHuespedes = numeroHuespedes; }
    public String getMensaje() { return mensaje; }
    public void setMensaje(String mensaje) { this.mensaje = mensaje; }
    public String getEstado() { return estado; }
    public void setEstado(String estado) { this.estado = estado; }
    public LocalDateTime getFechaCreacion() { return fechaCreacion; }
    public void setFechaCreacion(LocalDateTime fechaCreacion) { this.fechaCreacion = fechaCreacion; }
}
