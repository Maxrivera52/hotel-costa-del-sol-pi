package com.utp.hotelcostadelsol.service;

import com.utp.hotelcostadelsol.model.dto.EstanciaDTO;
import com.utp.hotelcostadelsol.model.dto.PagoDTO;
import com.utp.hotelcostadelsol.model.dto.ReservaDTO;
import com.utp.hotelcostadelsol.model.dto.UsuarioDTO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Pruebas unitarias TDD para ComprobantePdfService (Boleta, Factura con IGV 18% y Voucher PDF).
 */
class ComprobantePdfServiceTest {

    private final IComprobantePdfService pdfService = new ComprobantePdfService();

    @Test
    @DisplayName("Debe generar PDF valido para Boleta, Factura con RUC y Voucher de Reserva")
    void shouldGenerateValidPdfDocuments() {
        ReservaDTO reserva = new ReservaDTO(3, "WYN-2026-PDF003", 3, "Joel Cori Alarcón",
                2, "Habitacion Matrimonial Deluxe", 3, "201",
                LocalDate.of(2026, 11, 15), LocalDate.of(2026, 11, 17),
                2, new BigDecimal("360.00"), new BigDecimal("40.00"), new BigDecimal("400.00"),
                "CONFIRMADA", "WEB", "");
        UsuarioDTO cliente = new UsuarioDTO(3, 3, "ROLE_CLIENTE", "Cliente Huesped",
                "cliente", "Joel Cori Alarcón", "joel@correo.com", "ACTIVO");
        cliente.setDocumentoTipo("DNI");
        cliente.setDocumentoNumero("70334455");

        List<PagoDTO> pagos = List.of(new PagoDTO(1, 3, "WYN-2026-PDF003", new BigDecimal("400.00"),
                "TARJETA_CREDITO", "OP-100", "V.pdf", "VERIFICADO", 2, LocalDateTime.now()));
        EstanciaDTO estancia = new EstanciaDTO(1, 3, "WYN-2026-PDF003", "Joel Cori", "201",
                LocalDateTime.now(), null, "KEY-201", new BigDecimal("50.00"), "");

        byte[] boleta = pdfService.generarComprobantePdf(reserva, cliente, pagos, estancia, false, null, null, null);
        assertTrue(new String(boleta, 0, 5, StandardCharsets.US_ASCII).startsWith("%PDF-"));

        byte[] factura = pdfService.generarComprobantePdf(
                reserva, cliente, pagos, estancia, true, "20123456789", "Empresa Ejemplo S.A.C.", "Lima, Perú"
        );
        assertTrue(new String(factura, 0, 5, StandardCharsets.US_ASCII).startsWith("%PDF-"));

        byte[] voucher = pdfService.generarVoucherReservaPdf(reserva, cliente);
        assertTrue(new String(voucher, 0, 5, StandardCharsets.US_ASCII).startsWith("%PDF-"));
    }

    @Test
    @DisplayName("Debe exigir RUC de 11 digitos y razon social al emitir Factura")
    void shouldRequireValidRucAndRazonSocialForInvoice() {
        ReservaDTO reserva = new ReservaDTO();
        reserva.setIdReserva(1);
        reserva.setCodigoReserva("WYN-1");
        reserva.setFechaCheckin(LocalDate.now());
        reserva.setFechaCheckout(LocalDate.now().plusDays(1));
        reserva.setPrecioAlojamiento(new BigDecimal("180.00"));
        reserva.setMontoTotal(new BigDecimal("180.00"));

        assertThrows(IllegalArgumentException.class, () -> pdfService.generarComprobantePdf(
                reserva, null, List.of(), null, true, "123", "Empresa S.A.C.", "Lima"
        ));
    }

    @Test
    @DisplayName("La Boleta desglosa el valor de venta y el IGV del 18% incluido en el total")
    void shouldShowIgvBreakdownOnBoleta() throws Exception {
        ReservaDTO reserva = new ReservaDTO();
        reserva.setIdReserva(7);
        reserva.setCodigoReserva("WYN-2026-IGV007");
        reserva.setNombreCliente("Joel Cori");
        reserva.setNombreTipoHabitacion("Simple");
        reserva.setFechaCheckin(LocalDate.of(2026, 11, 15));
        reserva.setFechaCheckout(LocalDate.of(2026, 11, 16));
        reserva.setPrecioAlojamiento(new BigDecimal("118.00"));
        reserva.setMontoTotal(new BigDecimal("118.00"));

        byte[] boleta = pdfService.generarComprobantePdf(reserva, null, List.of(), null, false, null, null, null);

        String texto = new com.lowagie.text.pdf.parser.PdfTextExtractor(
                new com.lowagie.text.pdf.PdfReader(boleta)).getTextFromPage(1);
        assertTrue(texto.contains("IGV (18%)"), texto);
        assertTrue(texto.contains("100.00"), texto);
        assertTrue(texto.contains("18.00"), texto);
    }
}
