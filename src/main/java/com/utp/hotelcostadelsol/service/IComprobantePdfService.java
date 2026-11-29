package com.utp.hotelcostadelsol.service;

import com.utp.hotelcostadelsol.model.dto.EstanciaDTO;
import com.utp.hotelcostadelsol.model.dto.PagoDTO;
import com.utp.hotelcostadelsol.model.dto.ReservaDTO;
import com.utp.hotelcostadelsol.model.dto.UsuarioDTO;
import java.util.List;

/**
 * Contrato SOLID para la generacion de comprobantes PDF (Boleta, Factura y Voucher de Reserva).
 */
public interface IComprobantePdfService {

    byte[] generarComprobantePdf(ReservaDTO reserva, UsuarioDTO cliente, List<PagoDTO> pagos,
                                 EstanciaDTO estancia, boolean esFactura,
                                 String ruc, String razonSocial, String direccionFiscal);

    byte[] generarVoucherReservaPdf(ReservaDTO reserva, UsuarioDTO cliente);
}
