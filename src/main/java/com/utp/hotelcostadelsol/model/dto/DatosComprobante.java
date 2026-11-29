package com.utp.hotelcostadelsol.model.dto;

/**
 * Datos que Recepcion indica al cobrar para decidir que comprobante se emite.
 * Para una Boleta basta el tipo; para una Factura se requieren RUC y razon social.
 *
 * @param tipo            {@link ComprobanteDTO#TIPO_BOLETA} o {@link ComprobanteDTO#TIPO_FACTURA}
 * @param ruc             RUC de 11 digitos del adquiriente (solo Factura)
 * @param razonSocial     razon social del adquiriente (solo Factura)
 * @param direccionFiscal direccion fiscal del adquiriente (opcional)
 */
public record DatosComprobante(String tipo, String ruc, String razonSocial, String direccionFiscal) {

    public static DatosComprobante boleta() {
        return new DatosComprobante(ComprobanteDTO.TIPO_BOLETA, null, null, null);
    }

    public static DatosComprobante factura(String ruc, String razonSocial, String direccionFiscal) {
        return new DatosComprobante(ComprobanteDTO.TIPO_FACTURA, ruc, razonSocial, direccionFiscal);
    }

    public boolean esFactura() {
        return ComprobanteDTO.TIPO_FACTURA.equalsIgnoreCase(tipo == null ? "" : tipo.trim());
    }
}
