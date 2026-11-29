package com.utp.hotelcostadelsol.model.dto;

import java.io.Serializable;

/**
 * DTO para registrar al huesped titular y sus acompanantes en una estancia (RI04).
 */
public class HuespedEstanciaDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    private Integer idHuespedEstancia;
    private Integer idEstancia;
    private String nombreCompleto;
    private String documentoTipo;
    private String documentoNumero;
    private boolean esTitular;

    public HuespedEstanciaDTO() {
        this.documentoTipo = "DNI";
    }

    public HuespedEstanciaDTO(Integer idHuespedEstancia, Integer idEstancia, String nombreCompleto,
                              String documentoTipo, String documentoNumero, boolean esTitular) {
        this.idHuespedEstancia = idHuespedEstancia;
        this.idEstancia = idEstancia;
        this.nombreCompleto = nombreCompleto;
        this.documentoTipo = documentoTipo != null ? documentoTipo : "DNI";
        this.documentoNumero = documentoNumero;
        this.esTitular = esTitular;
    }

    public Integer getIdHuespedEstancia() { return idHuespedEstancia; }
    public void setIdHuespedEstancia(Integer idHuespedEstancia) { this.idHuespedEstancia = idHuespedEstancia; }
    public Integer getIdEstancia() { return idEstancia; }
    public void setIdEstancia(Integer idEstancia) { this.idEstancia = idEstancia; }
    public String getNombreCompleto() { return nombreCompleto; }
    public void setNombreCompleto(String nombreCompleto) { this.nombreCompleto = nombreCompleto; }
    public String getDocumentoTipo() { return documentoTipo; }
    public void setDocumentoTipo(String documentoTipo) { this.documentoTipo = documentoTipo; }
    public String getDocumentoNumero() { return documentoNumero; }
    public void setDocumentoNumero(String documentoNumero) { this.documentoNumero = documentoNumero; }
    public boolean isEsTitular() { return esTitular; }
    public void setEsTitular(boolean esTitular) { this.esTitular = esTitular; }
}
