package com.utp.hotelcostadelsol.model.dto;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * DTO de un comprobante de pago emitido (Boleta de Venta o Factura) por un pago verificado.
 * Guarda una copia de los datos del receptor y de los importes tal como fueron al emitirlo,
 * de modo que el PDF siempre pueda regenerarse identico aunque luego cambien el cliente o la reserva.
 */
public class ComprobanteDTO implements Serializable {
    private static final long serialVersionUID = 1L;
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    public static final String TIPO_BOLETA = "BOLETA";
    public static final String TIPO_FACTURA = "FACTURA";
    public static final String SERIE_BOLETA = "B001";
    public static final String SERIE_FACTURA = "F001";

    private Integer idComprobante;
    private Integer idPago;
    private Integer idReserva;
    private String codigoReserva;
    private Integer idCliente;
    private String tipo;
    private String serie;
    private Integer numero;
    private String receptorNombre;
    private String receptorDocumentoTipo;
    private String receptorDocumentoNumero;
    private String receptorDireccion;
    private String descripcion;
    private BigDecimal valorVenta;
    private BigDecimal igv;
    private BigDecimal total;
    private String metodoPago;
    private String numeroOperacion;
    private Integer idUsuarioEmisor;
    private LocalDateTime fechaEmision;

    public boolean isFactura() {
        return TIPO_FACTURA.equalsIgnoreCase(tipo);
    }

    /** Numero completo del comprobante, por ejemplo B001-000015. Vacio si aun no fue numerado. */
    public String getNumeroCompleto() {
        if (serie == null || numero == null) {
            return "";
        }
        return String.format("%s-%06d", serie, numero);
    }

    public String getFechaEmisionFormateada() {
        return fechaEmision != null ? fechaEmision.format(FMT) : "";
    }

    public Integer getIdComprobante() { return idComprobante; }
    public void setIdComprobante(Integer idComprobante) { this.idComprobante = idComprobante; }
    public Integer getIdPago() { return idPago; }
    public void setIdPago(Integer idPago) { this.idPago = idPago; }
    public Integer getIdReserva() { return idReserva; }
    public void setIdReserva(Integer idReserva) { this.idReserva = idReserva; }
    public String getCodigoReserva() { return codigoReserva; }
    public void setCodigoReserva(String codigoReserva) { this.codigoReserva = codigoReserva; }
    public Integer getIdCliente() { return idCliente; }
    public void setIdCliente(Integer idCliente) { this.idCliente = idCliente; }
    public String getTipo() { return tipo; }
    public void setTipo(String tipo) { this.tipo = tipo; }
    public String getSerie() { return serie; }
    public void setSerie(String serie) { this.serie = serie; }
    public Integer getNumero() { return numero; }
    public void setNumero(Integer numero) { this.numero = numero; }
    public String getReceptorNombre() { return receptorNombre; }
    public void setReceptorNombre(String receptorNombre) { this.receptorNombre = receptorNombre; }
    public String getReceptorDocumentoTipo() { return receptorDocumentoTipo; }
    public void setReceptorDocumentoTipo(String receptorDocumentoTipo) { this.receptorDocumentoTipo = receptorDocumentoTipo; }
    public String getReceptorDocumentoNumero() { return receptorDocumentoNumero; }
    public void setReceptorDocumentoNumero(String receptorDocumentoNumero) { this.receptorDocumentoNumero = receptorDocumentoNumero; }
    public String getReceptorDireccion() { return receptorDireccion; }
    public void setReceptorDireccion(String receptorDireccion) { this.receptorDireccion = receptorDireccion; }
    public String getDescripcion() { return descripcion; }
    public void setDescripcion(String descripcion) { this.descripcion = descripcion; }
    public BigDecimal getValorVenta() { return valorVenta; }
    public void setValorVenta(BigDecimal valorVenta) { this.valorVenta = valorVenta; }
    public BigDecimal getIgv() { return igv; }
    public void setIgv(BigDecimal igv) { this.igv = igv; }
    public BigDecimal getTotal() { return total; }
    public void setTotal(BigDecimal total) { this.total = total; }
    public String getMetodoPago() { return metodoPago; }
    public void setMetodoPago(String metodoPago) { this.metodoPago = metodoPago; }
    public String getNumeroOperacion() { return numeroOperacion; }
    public void setNumeroOperacion(String numeroOperacion) { this.numeroOperacion = numeroOperacion; }
    public Integer getIdUsuarioEmisor() { return idUsuarioEmisor; }
    public void setIdUsuarioEmisor(Integer idUsuarioEmisor) { this.idUsuarioEmisor = idUsuarioEmisor; }
    public LocalDateTime getFechaEmision() { return fechaEmision; }
    public void setFechaEmision(LocalDateTime fechaEmision) { this.fechaEmision = fechaEmision; }
}
