package com.utp.hotelcostadelsol.model.dto;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * DTO que representa un servicio o amenidad adicional facturable del hotel.
 */
public class ServicioAdicionalDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Integer idServicio;
    private String codigo;
    private String nombre;
    private String descripcion;
    private BigDecimal precio;
    private String unidad;
    private String imagenUrl;
    private boolean activo;

    public ServicioAdicionalDTO() {
        this.precio = BigDecimal.ZERO;
        this.activo = true;
    }

    public ServicioAdicionalDTO(Integer idServicio, String codigo, String nombre, String descripcion,
                                BigDecimal precio, String unidad, String imagenUrl, boolean activo) {
        this.idServicio = idServicio;
        this.codigo = codigo;
        this.nombre = nombre;
        this.descripcion = descripcion;
        this.precio = precio != null ? precio : BigDecimal.ZERO;
        this.unidad = unidad;
        this.imagenUrl = imagenUrl;
        this.activo = activo;
    }

    public Integer getIdServicio() { return idServicio; }
    public String getIdServicioStr() { return idServicio != null ? String.valueOf(idServicio) : ""; }
    public void setIdServicio(Integer idServicio) { this.idServicio = idServicio; }
    public String getCodigo() { return codigo; }
    public void setCodigo(String codigo) { this.codigo = codigo; }
    public String getNombre() { return nombre; }
    public void setNombre(String nombre) { this.nombre = nombre; }
    public String getDescripcion() { return descripcion; }
    public void setDescripcion(String descripcion) { this.descripcion = descripcion; }
    public BigDecimal getPrecio() { return precio; }
    public void setPrecio(BigDecimal precio) { this.precio = precio; }
    public String getUnidad() { return unidad; }
    public void setUnidad(String unidad) { this.unidad = unidad; }
    public String getImagenUrl() { return imagenUrl; }
    public void setImagenUrl(String imagenUrl) { this.imagenUrl = imagenUrl; }
    public boolean isActivo() { return activo; }
    public void setActivo(boolean activo) { this.activo = activo; }
}
