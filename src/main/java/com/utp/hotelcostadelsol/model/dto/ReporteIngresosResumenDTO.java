package com.utp.hotelcostadelsol.model.dto;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * DTO consolidado para reportes gerenciales de reservas, ocupacion e ingresos cobrados por periodo (CU12 / RN09).
 */
public class ReporteIngresosResumenDTO implements Serializable {
    private static final long serialVersionUID = 1L;

    private LocalDate fechaInicio;
    private LocalDate fechaFin;
    private int totalReservasPeriodo;
    private BigDecimal montoTotalReservado;
    private int cantidadPagosVerificados;
    private BigDecimal montoTotalCobrado;
    private Map<String, BigDecimal> ingresosPorMetodo;
    private List<ReservaDTO> reservas;
    private List<PagoDTO> pagos;
    private List<ReporteOcupacionDTO> ocupacionPorTipo;

    public ReporteIngresosResumenDTO() {
        this.montoTotalReservado = BigDecimal.ZERO;
        this.montoTotalCobrado = BigDecimal.ZERO;
        this.ingresosPorMetodo = Map.of();
        this.reservas = List.of();
        this.pagos = List.of();
        this.ocupacionPorTipo = List.of();
    }

    public LocalDate getFechaInicio() { return fechaInicio; }
    public void setFechaInicio(LocalDate fechaInicio) { this.fechaInicio = fechaInicio; }
    public LocalDate getFechaFin() { return fechaFin; }
    public void setFechaFin(LocalDate fechaFin) { this.fechaFin = fechaFin; }
    public int getTotalReservasPeriodo() { return totalReservasPeriodo; }
    public void setTotalReservasPeriodo(int totalReservasPeriodo) { this.totalReservasPeriodo = totalReservasPeriodo; }
    public BigDecimal getMontoTotalReservado() { return montoTotalReservado; }
    public void setMontoTotalReservado(BigDecimal montoTotalReservado) { this.montoTotalReservado = montoTotalReservado; }
    public int getCantidadPagosVerificados() { return cantidadPagosVerificados; }
    public void setCantidadPagosVerificados(int cantidadPagosVerificados) { this.cantidadPagosVerificados = cantidadPagosVerificados; }
    public BigDecimal getMontoTotalCobrado() { return montoTotalCobrado; }
    public void setMontoTotalCobrado(BigDecimal montoTotalCobrado) { this.montoTotalCobrado = montoTotalCobrado; }
    public Map<String, BigDecimal> getIngresosPorMetodo() { return ingresosPorMetodo; }
    public void setIngresosPorMetodo(Map<String, BigDecimal> ingresosPorMetodo) { this.ingresosPorMetodo = ingresosPorMetodo; }
    public List<ReservaDTO> getReservas() { return reservas; }
    public void setReservas(List<ReservaDTO> reservas) { this.reservas = reservas; }
    public List<PagoDTO> getPagos() { return pagos; }
    public void setPagos(List<PagoDTO> pagos) { this.pagos = pagos; }
    public List<ReporteOcupacionDTO> getOcupacionPorTipo() { return ocupacionPorTipo; }
    public void setOcupacionPorTipo(List<ReporteOcupacionDTO> ocupacionPorTipo) { this.ocupacionPorTipo = ocupacionPorTipo; }
}
