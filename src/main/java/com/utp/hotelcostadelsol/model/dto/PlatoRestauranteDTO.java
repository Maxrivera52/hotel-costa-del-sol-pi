package com.utp.hotelcostadelsol.model.dto;

import java.io.Serializable;
import java.math.BigDecimal;

/**
 * DTO que representa un plato o menú de la carta del Restaurante Paprika del hotel.
 */
public class PlatoRestauranteDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Integer idPlato;
    private String codigo;
    private String categoria;
    private String titulo;
    private String descripcion;
    private BigDecimal precio;
    private String precioTexto;
    private String badge;
    private String nota;
    private String imagenUrl;
    private boolean activo;

    public PlatoRestauranteDTO() {
        this.precio = BigDecimal.ZERO;
        this.activo = true;
    }

    public PlatoRestauranteDTO(Integer idPlato, String codigo, String categoria, String titulo,
                               String descripcion, BigDecimal precio, String precioTexto,
                               String badge, String nota, String imagenUrl, boolean activo) {
        this.idPlato = idPlato;
        this.codigo = codigo;
        this.categoria = categoria;
        this.titulo = titulo;
        this.descripcion = descripcion;
        this.precio = precio != null ? precio : BigDecimal.ZERO;
        this.precioTexto = precioTexto;
        this.badge = badge;
        this.nota = nota;
        this.imagenUrl = imagenUrl;
        this.activo = activo;
    }

    public Integer getIdPlato() { return idPlato; }
    public void setIdPlato(Integer idPlato) { this.idPlato = idPlato; }
    public String getCodigo() { return codigo; }
    public void setCodigo(String codigo) { this.codigo = codigo; }
    public String getCategoria() { return categoria; }
    public void setCategoria(String categoria) { this.categoria = categoria; }
    public String getTitulo() { return titulo; }
    public void setTitulo(String titulo) { this.titulo = titulo; }
    public String getDescripcion() { return descripcion; }
    public void setDescripcion(String descripcion) { this.descripcion = descripcion; }
    public BigDecimal getPrecio() { return precio; }
    public void setPrecio(BigDecimal precio) { this.precio = precio; }
    public String getPrecioTexto() { return precioTexto; }
    public void setPrecioTexto(String precioTexto) { this.precioTexto = precioTexto; }
    public String getBadge() { return badge; }
    public void setBadge(String badge) { this.badge = badge; }
    public String getNota() { return nota; }
    public void setNota(String nota) { this.nota = nota; }
    public String getImagenUrl() { return imagenUrl; }
    public void setImagenUrl(String imagenUrl) { this.imagenUrl = imagenUrl; }
    public boolean isActivo() { return activo; }
    public void setActivo(boolean activo) { this.activo = activo; }
}
