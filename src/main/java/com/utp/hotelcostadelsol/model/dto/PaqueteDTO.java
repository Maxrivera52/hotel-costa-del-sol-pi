package com.utp.hotelcostadelsol.model.dto;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/**
 * DTO que representa un paquete comercial especial del hotel y su lista de inclusiones.
 */
public class PaqueteDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Integer idPaquete;
    private String codigo;
    private String titulo;
    private String badge;
    private BigDecimal precio;
    private String precioTexto;
    private String descripcion;
    private String nota;
    private String imagenUrl;
    private boolean activo;
    private List<String> detalles;

    public PaqueteDTO() {
        this.precio = BigDecimal.ZERO;
        this.activo = true;
        this.detalles = new ArrayList<>();
    }

    public PaqueteDTO(Integer idPaquete, String codigo, String titulo, String badge, BigDecimal precio,
                      String precioTexto, String descripcion, String nota, String imagenUrl,
                      boolean activo, List<String> detalles) {
        this.idPaquete = idPaquete;
        this.codigo = codigo;
        this.titulo = titulo;
        this.badge = badge;
        this.precio = precio != null ? precio : BigDecimal.ZERO;
        this.precioTexto = precioTexto;
        this.descripcion = descripcion;
        this.nota = nota;
        this.imagenUrl = imagenUrl;
        this.activo = activo;
        this.detalles = detalles != null ? new ArrayList<>(detalles) : new ArrayList<>();
    }

    public Integer getIdPaquete() { return idPaquete; }
    public void setIdPaquete(Integer idPaquete) { this.idPaquete = idPaquete; }
    public String getCodigo() { return codigo; }
    public void setCodigo(String codigo) { this.codigo = codigo; }
    public String getTitulo() { return titulo; }
    public void setTitulo(String titulo) { this.titulo = titulo; }
    public String getBadge() { return badge; }
    public void setBadge(String badge) { this.badge = badge; }
    public BigDecimal getPrecio() { return precio; }
    public void setPrecio(BigDecimal precio) { this.precio = precio; }
    public String getPrecioTexto() { return precioTexto; }
    public void setPrecioTexto(String precioTexto) { this.precioTexto = precioTexto; }
    public String getDescripcion() { return descripcion; }
    public void setDescripcion(String descripcion) { this.descripcion = descripcion; }
    public String getNota() { return nota; }
    public void setNota(String nota) { this.nota = nota; }
    public String getImagenUrl() { return imagenUrl; }
    public void setImagenUrl(String imagenUrl) { this.imagenUrl = imagenUrl; }
    public boolean isActivo() { return activo; }
    public void setActivo(boolean activo) { this.activo = activo; }
    public List<String> getDetalles() { return detalles; }
    public void setDetalles(List<String> detalles) { this.detalles = detalles != null ? detalles : new ArrayList<>(); }
}
