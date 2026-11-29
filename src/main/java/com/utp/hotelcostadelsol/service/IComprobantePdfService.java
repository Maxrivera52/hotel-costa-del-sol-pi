package com.utp.hotelcostadelsol.service;

import com.utp.hotelcostadelsol.model.dto.ComprobanteDTO;
import com.utp.hotelcostadelsol.model.dto.ReservaDTO;
import com.utp.hotelcostadelsol.model.dto.UsuarioDTO;

/**
 * Contrato SOLID para la generacion de comprobantes PDF (Boleta, Factura y Voucher de Reserva).
 */
public interface IComprobantePdfService {

    /** Dibuja el PDF de un comprobante emitido usando unicamente sus datos almacenados. */
    byte[] generarComprobantePdf(ComprobanteDTO comprobante);

    byte[] generarVoucherReservaPdf(ReservaDTO reserva, UsuarioDTO cliente);
}
