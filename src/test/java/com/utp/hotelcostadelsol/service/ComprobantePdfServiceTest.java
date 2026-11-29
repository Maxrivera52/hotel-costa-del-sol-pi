package com.utp.hotelcostadelsol.service;

import com.lowagie.text.pdf.PdfReader;
import com.lowagie.text.pdf.parser.PdfTextExtractor;
import com.utp.hotelcostadelsol.model.dto.ComprobanteDTO;
import com.utp.hotelcostadelsol.model.dto.ReservaDTO;
import com.utp.hotelcostadelsol.model.dto.UsuarioDTO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pruebas unitarias TDD para ComprobantePdfService: el PDF de Boleta/Factura se dibuja unicamente
 * con los datos almacenados del comprobante, y el Voucher con los de la reserva.
 */
class ComprobantePdfServiceTest {

    private final IComprobantePdfService pdfService = new ComprobantePdfService();

    private ComprobanteDTO boletaAlmacenada() {
        ComprobanteDTO c = new ComprobanteDTO();
        c.setIdComprobante(15);
        c.setIdPago(21);
        c.setIdReserva(7);
        c.setCodigoReserva("WYN-2026-IGV007");
        c.setIdCliente(3);
        c.setTipo(ComprobanteDTO.TIPO_BOLETA);
        c.setSerie(ComprobanteDTO.SERIE_BOLETA);
        c.setNumero(7);
        c.setReceptorNombre("Joel Cori Alarcon");
        c.setReceptorDocumentoTipo("DNI");
        c.setReceptorDocumentoNumero("70334455");
        c.setDescripcion("Servicio de hospedaje - Reserva WYN-2026-IGV007 - Habitacion Simple Confort (2026-11-15 al 2026-11-16)");
        c.setValorVenta(new BigDecimal("100.00"));
        c.setIgv(new BigDecimal("18.00"));
        c.setTotal(new BigDecimal("118.00"));
        c.setMetodoPago("TARJETA_CREDITO");
        c.setNumeroOperacion("OP-100");
        c.setIdUsuarioEmisor(2);
        c.setFechaEmision(LocalDateTime.of(2026, 11, 14, 9, 30));
        return c;
    }

    private ComprobanteDTO facturaAlmacenada() {
        ComprobanteDTO c = boletaAlmacenada();
        c.setTipo(ComprobanteDTO.TIPO_FACTURA);
        c.setSerie(ComprobanteDTO.SERIE_FACTURA);
        c.setNumero(2);
        c.setReceptorNombre("Inversiones Norte S.A.C.");
        c.setReceptorDocumentoTipo("RUC");
        c.setReceptorDocumentoNumero("20601234567");
        c.setReceptorDireccion("Av. Balta 120, Chiclayo");
        return c;
    }

    private static String textoDe(byte[] pdf) throws Exception {
        return new PdfTextExtractor(new PdfReader(pdf)).getTextFromPage(1);
    }

    private static boolean esPdf(byte[] bytes) {
        return new String(bytes, 0, 5, StandardCharsets.US_ASCII).startsWith("%PDF-");
    }

    @Test
    @DisplayName("Debe generar PDF valido para Boleta, Factura y Voucher de Reserva")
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

        assertTrue(esPdf(pdfService.generarComprobantePdf(boletaAlmacenada())));
        assertTrue(esPdf(pdfService.generarComprobantePdf(facturaAlmacenada())));
        assertTrue(esPdf(pdfService.generarVoucherReservaPdf(reserva, cliente)));
    }

    @Test
    @DisplayName("El Voucher muestra las fechas de estadia como dia/mes/año, igual que la boleta, y su fecha de emision")
    void shouldRenderVoucherDatesLikeBoletaAndItsIssueDate() throws Exception {
        ReservaDTO reserva = new ReservaDTO(3, "WYN-2026-PDF003", 3, "Joel Cori Alarcon",
                2, "Habitacion Matrimonial Deluxe", 3, "201",
                LocalDate.of(2026, 12, 3), LocalDate.of(2026, 12, 5),
                2, new BigDecimal("360.00"), new BigDecimal("40.00"), new BigDecimal("400.00"),
                "CONFIRMADA", "WEB", "");
        Clock reloj = Clock.fixed(LocalDateTime.of(2026, 11, 29, 9, 5).atZone(ZoneId.systemDefault()).toInstant(),
                ZoneId.systemDefault());

        String texto = textoDe(new ComprobantePdfService(reloj).generarVoucherReservaPdf(reserva, null));

        assertTrue(texto.contains("03/12/2026"), texto);
        assertTrue(texto.contains("05/12/2026"), texto);
        assertFalse(texto.contains("2026-12-03"), texto);
        assertFalse(texto.contains("2026-12-05"), texto);
        assertTrue(texto.contains("Emisión: 29/11/2026 09:05"), texto);
        assertTrue(texto.contains("WYN-2026-PDF003"), texto);
    }

    @Test
    @DisplayName("La Boleta muestra su numero, el cliente y el desglose de IGV tal como fueron almacenados")
    void shouldRenderStoredBoletaData() throws Exception {
        String texto = textoDe(pdfService.generarComprobantePdf(boletaAlmacenada()));

        assertTrue(texto.contains("BOLETA DE VENTA"), texto);
        assertTrue(texto.contains("B001-000007"), texto);
        assertTrue(texto.contains("Joel Cori Alarcon"), texto);
        assertTrue(texto.contains("DNI: 70334455"), texto);
        assertTrue(texto.contains("WYN-2026-IGV007"), texto);
        assertTrue(texto.contains("IGV (18%)"), texto);
        assertTrue(texto.contains("100.00"), texto);
        assertTrue(texto.contains("18.00"), texto);
        assertTrue(texto.contains("118.00"), texto);
        assertTrue(texto.contains("14/11/2026"), texto);
        assertFalse(texto.contains("FACTURA"), texto);
    }

    @Test
    @DisplayName("La Factura muestra su numero y el RUC, razon social y direccion fiscal almacenados")
    void shouldRenderStoredFacturaData() throws Exception {
        String texto = textoDe(pdfService.generarComprobantePdf(facturaAlmacenada()));

        assertTrue(texto.contains("FACTURA"), texto);
        assertTrue(texto.contains("F001-000002"), texto);
        assertTrue(texto.contains("Inversiones Norte S.A.C."), texto);
        assertTrue(texto.contains("20601234567"), texto);
        assertFalse(texto.contains("RUC: 20601234567"), "El RUC del cliente no debe repetir su etiqueta: " + texto);
        assertTrue(texto.contains("Av. Balta 120, Chiclayo"), texto);
        assertFalse(texto.contains("BOLETA DE VENTA"), texto);
    }

    @Test
    @DisplayName("No se dibuja un comprobante que aun no fue numerado y almacenado")
    void shouldRefuseToRenderUnstoredComprobante() {
        ComprobanteDTO sinNumero = boletaAlmacenada();
        sinNumero.setNumero(null);

        assertThrows(IllegalArgumentException.class, () -> pdfService.generarComprobantePdf(sinNumero));
    }
}
