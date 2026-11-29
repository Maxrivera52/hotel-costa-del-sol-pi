package com.utp.hotelcostadelsol.service;

import com.google.common.base.Preconditions;
import com.lowagie.text.Document;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import com.utp.hotelcostadelsol.model.FormatoFecha;
import com.utp.hotelcostadelsol.model.dto.ComprobanteDTO;
import com.utp.hotelcostadelsol.model.dto.ReservaDTO;
import com.utp.hotelcostadelsol.model.dto.UsuarioDTO;
import org.apache.commons.lang3.StringUtils;

import java.awt.Color;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Servicio que dibuja en PDF, mediante OpenPDF (com.lowagie.text), los comprobantes ya emitidos y
 * almacenados (Boleta de Venta y Factura con IGV 18%) y el Voucher de Reserva.
 */
public class ComprobantePdfService implements IComprobantePdfService {

    private static final Color BRAND_DARK = new Color(30, 42, 58);
    private static final Color BRAND_GOLD = new Color(199, 164, 75);
    private static final Color ROW_ALT = new Color(245, 247, 250);
    private static final DateTimeFormatter FECHA_EMISION = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    /** Reloj con el que se fecha el voucher; las pruebas lo fijan para obtener un resultado estable. */
    private final Clock reloj;

    public ComprobantePdfService() {
        this(Clock.systemDefaultZone());
    }

    ComprobantePdfService(Clock reloj) {
        this.reloj = Preconditions.checkNotNull(reloj, "El reloj es obligatorio.");
    }

    @Override
    public byte[] generarComprobantePdf(ComprobanteDTO comprobante) {
        Preconditions.checkNotNull(comprobante, "El comprobante es obligatorio para generar su PDF.");
        Preconditions.checkArgument(comprobante.getNumero() != null && StringUtils.isNotBlank(comprobante.getSerie()),
                "Solo se puede generar el PDF de un comprobante emitido y numerado.");
        boolean esFactura = comprobante.isFactura();

        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Document doc = new Document(PageSize.A4, 36, 36, 36, 36);
            PdfWriter.getInstance(doc, out);
            doc.open();

            Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16, Color.WHITE);
            Font subTitleFont = FontFactory.getFont(FontFactory.HELVETICA, 9, BRAND_GOLD);
            Font sectionFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11, BRAND_DARK);
            Font boldFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9, Color.DARK_GRAY);
            Font normalFont = FontFactory.getFont(FontFactory.HELVETICA, 9, Color.DARK_GRAY);
            Font headerTableFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9, Color.WHITE);

            String tipoDocTitulo = esFactura ? "FACTURA ELECTRÓNICA" : "BOLETA DE VENTA";
            String fechaEmision = comprobante.getFechaEmision() != null
                    ? comprobante.getFechaEmision().format(FECHA_EMISION) : "-";

            // Cabecera institucional
            PdfPTable header = new PdfPTable(2);
            header.setWidthPercentage(100);
            header.setWidths(new float[]{65f, 35f});

            PdfPCell leftHeader = new PdfPCell();
            leftHeader.setBackgroundColor(BRAND_DARK);
            leftHeader.setPadding(12);
            leftHeader.setBorder(0);
            leftHeader.addElement(new Paragraph("WYNDHAM · COSTA DEL SOL CHICLAYO", titleFont));
            leftHeader.addElement(new Paragraph("Av. José Balta 399, Chiclayo - Lambayeque, Perú | RUC: 20123456789", subTitleFont));
            header.addCell(leftHeader);

            PdfPCell rightHeader = new PdfPCell();
            rightHeader.setBackgroundColor(BRAND_DARK);
            rightHeader.setPadding(12);
            rightHeader.setBorder(0);
            rightHeader.setHorizontalAlignment(Element.ALIGN_RIGHT);
            Paragraph pTipo = new Paragraph(tipoDocTitulo, FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11, BRAND_GOLD));
            pTipo.setAlignment(Element.ALIGN_RIGHT);
            Paragraph pNum = new Paragraph(comprobante.getNumeroCompleto(), FontFactory.getFont(FontFactory.HELVETICA_BOLD, 12, Color.WHITE));
            pNum.setAlignment(Element.ALIGN_RIGHT);
            Paragraph pFecha = new Paragraph("Emisión: " + fechaEmision, FontFactory.getFont(FontFactory.HELVETICA, 8, Color.LIGHT_GRAY));
            pFecha.setAlignment(Element.ALIGN_RIGHT);
            rightHeader.addElement(pTipo);
            rightHeader.addElement(pNum);
            rightHeader.addElement(pFecha);
            header.addCell(rightHeader);

            doc.add(header);
            doc.add(new Paragraph(" "));

            // Datos del receptor tal como se almacenaron al emitir
            PdfPTable infoTable = new PdfPTable(2);
            infoTable.setWidthPercentage(100);
            infoTable.setSpacingAfter(12);

            String numeroDocumento = StringUtils.defaultIfBlank(comprobante.getReceptorDocumentoNumero(), "-");
            String documentoReceptor = esFactura
                    ? numeroDocumento
                    : StringUtils.defaultIfBlank(comprobante.getReceptorDocumentoTipo(), "DOC") + ": " + numeroDocumento;

            addInfoCell(infoTable, esFactura ? "RAZÓN SOCIAL" : "CLIENTE",
                    StringUtils.defaultIfBlank(comprobante.getReceptorNombre(), "-"), boldFont, normalFont);
            addInfoCell(infoTable, esFactura ? "RUC" : "DOCUMENTO", documentoReceptor, boldFont, normalFont);
            if (esFactura) {
                addInfoCell(infoTable, "DIRECCIÓN FISCAL",
                        StringUtils.defaultIfBlank(comprobante.getReceptorDireccion(), "-"), boldFont, normalFont);
            } else {
                addInfoCell(infoTable, "FECHA DE EMISIÓN", fechaEmision, boldFont, normalFont);
            }
            addInfoCell(infoTable, "CÓDIGO DE RESERVA", StringUtils.defaultIfBlank(comprobante.getCodigoReserva(), "-"), boldFont, normalFont);
            addInfoCell(infoTable, "FORMA DE PAGO",
                    StringUtils.defaultIfBlank(comprobante.getMetodoPago(), "-").replace('_', ' '), boldFont, normalFont);
            addInfoCell(infoTable, "N° DE OPERACIÓN", StringUtils.defaultIfBlank(comprobante.getNumeroOperacion(), "-"), boldFont, normalFont);

            doc.add(infoTable);

            // Detalle: el comprobante ampara el importe del pago verificado
            BigDecimal total = importe(comprobante.getTotal());
            PdfPTable detail = new PdfPTable(4);
            detail.setWidthPercentage(100);
            detail.setWidths(new float[]{50f, 15f, 17f, 18f});
            detail.setSpacingAfter(12);

            addTableHeader(detail, new String[]{"Descripción", "Cant.", "P. Unit. (S/)", "Importe (S/)"}, headerTableFont);
            addDetailRow(detail, StringUtils.defaultIfBlank(comprobante.getDescripcion(), "Servicio de hospedaje"),
                    "1", total, total, normalFont, false);

            doc.add(detail);

            PdfPTable totals = new PdfPTable(2);
            totals.setWidthPercentage(45);
            totals.setHorizontalAlignment(Element.ALIGN_RIGHT);
            totals.setSpacingAfter(14);

            // Los precios incluyen IGV: boleta y factura desglosan el valor de venta y el 18% de IGV
            addTotalRow(totals, "Valor de Venta:",
                    "S/ " + importe(comprobante.getValorVenta()), normalFont);
            addTotalRow(totals, "IGV (18%):", "S/ " + importe(comprobante.getIgv()), normalFont);
            addTotalRow(totals, "IMPORTE TOTAL:", "S/ " + total, sectionFont);

            doc.add(totals);

            Paragraph footerBox = new Paragraph(
                    "Comprobante cancelado. Documento emitido por el Sistema de Gestión Hotelera Wyndham Costa del Sol Chiclayo.",
                    boldFont
            );
            footerBox.setSpacingBefore(6);
            doc.add(footerBox);

            doc.close();
            return out.toByteArray();
        } catch (Exception e) {
            throw new RuntimeException("Error al generar comprobante PDF: " + e.getMessage(), e);
        }
    }

    private static BigDecimal importe(BigDecimal valor) {
        return (valor != null ? valor : BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
    }

    @Override
    public byte[] generarVoucherReservaPdf(ReservaDTO reserva, UsuarioDTO cliente) {
        Preconditions.checkNotNull(reserva, "La reserva es obligatoria para generar voucher.");
        try (ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Document doc = new Document(PageSize.A4, 36, 36, 36, 36);
            PdfWriter.getInstance(doc, out);
            doc.open();

            Font titleFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 16, Color.WHITE);
            Font goldFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 11, BRAND_GOLD);
            Font boldFont = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 10, BRAND_DARK);
            Font normalFont = FontFactory.getFont(FontFactory.HELVETICA, 10, Color.DARK_GRAY);

            PdfPTable banner = new PdfPTable(1);
            banner.setWidthPercentage(100);
            PdfPCell cell = new PdfPCell();
            cell.setBackgroundColor(BRAND_DARK);
            cell.setPadding(14);
            cell.setBorder(0);
            cell.addElement(new Paragraph("HOTEL WYNDHAM COSTA DEL SOL CHICLAYO", titleFont));
            cell.addElement(new Paragraph("VOUCHER OFICIAL DE RESERVA · CÓDIGO " + reserva.getCodigoReserva(), goldFont));
            // El voucher no se almacena: su fecha de emision es el momento en que se genera
            cell.addElement(new Paragraph("Emisión: " + LocalDateTime.now(reloj).format(FECHA_EMISION),
                    FontFactory.getFont(FontFactory.HELVETICA, 8, Color.LIGHT_GRAY)));
            banner.addCell(cell);
            doc.add(banner);
            doc.add(new Paragraph(" "));

            PdfPTable info = new PdfPTable(2);
            info.setWidthPercentage(100);
            addInfoCell(info, "HUÉSPED TITULAR", StringUtils.defaultIfBlank(reserva.getNombreCliente(), "Cliente"), boldFont, normalFont);
            addInfoCell(info, "DOCUMENTO", cliente != null && StringUtils.isNotBlank(cliente.getDocumentoNumero())
                    ? cliente.getDocumentoTipo() + " " + cliente.getDocumentoNumero() : "Por confirmar", boldFont, normalFont);
            addInfoCell(info, "CATEGORÍA", StringUtils.defaultString(reserva.getNombreTipoHabitacion()), boldFont, normalFont);
            addInfoCell(info, "HABITACIÓN ASIGNADA", StringUtils.defaultIfBlank(reserva.getNumeroHabitacion(), "Asignación en Check-in"), boldFont, normalFont);
            addInfoCell(info, "CHECK-IN", FormatoFecha.corta(reserva.getFechaCheckin()), boldFont, normalFont);
            addInfoCell(info, "CHECK-OUT", FormatoFecha.corta(reserva.getFechaCheckout()), boldFont, normalFont);
            addInfoCell(info, "NOCHES / HUÉSPEDES", reserva.getCantidadNoches() + " noche(s) · " + reserva.getNumeroHuespedes() + " huésped(es)", boldFont, normalFont);
            addInfoCell(info, "ESTADO ACTUAL", StringUtils.defaultString(reserva.getEstado()), boldFont, normalFont);
            addInfoCell(info, "IMPORTE TOTAL", "S/ " + reserva.getMontoTotal(), boldFont, normalFont);
            addInfoCell(info, "CANAL DE RESERVA", StringUtils.defaultString(reserva.getOrigen()), boldFont, normalFont);

            doc.add(info);
            doc.add(new Paragraph(" "));
            doc.add(new Paragraph("Presente este voucher en Recepción al momento de realizar su Check-in. Av. José Balta 399, Chiclayo.", normalFont));

            doc.close();
            return out.toByteArray();
        } catch (Exception e) {
            throw new RuntimeException("Error al generar voucher PDF: " + e.getMessage(), e);
        }
    }

    private void addInfoCell(PdfPTable table, String label, String value, Font labelFont, Font valueFont) {
        PdfPCell cell = new PdfPCell();
        cell.setPadding(7);
        cell.setBorderColor(Color.LIGHT_GRAY);
        cell.addElement(new Paragraph(label, FontFactory.getFont(FontFactory.HELVETICA_BOLD, 7, Color.GRAY)));
        cell.addElement(new Paragraph(value, valueFont));
        table.addCell(cell);
    }

    private void addTableHeader(PdfPTable table, String[] headers, Font font) {
        for (String h : headers) {
            PdfPCell cell = new PdfPCell(new Phrase(h, font));
            cell.setBackgroundColor(BRAND_DARK);
            cell.setPadding(7);
            cell.setHorizontalAlignment(Element.ALIGN_CENTER);
            table.addCell(cell);
        }
    }

    private void addDetailRow(PdfPTable table, String desc, String cant, BigDecimal unit, BigDecimal imp, Font font, boolean shaded) {
        Color bg = shaded ? ROW_ALT : Color.WHITE;
        String[] vals = {desc, cant, unit.setScale(2, RoundingMode.HALF_UP).toString(), imp.setScale(2, RoundingMode.HALF_UP).toString()};
        int[] aligns = {Element.ALIGN_LEFT, Element.ALIGN_CENTER, Element.ALIGN_RIGHT, Element.ALIGN_RIGHT};
        for (int i = 0; i < vals.length; i++) {
            PdfPCell c = new PdfPCell(new Phrase(vals[i], font));
            c.setBackgroundColor(bg);
            c.setPadding(6);
            c.setHorizontalAlignment(aligns[i]);
            table.addCell(c);
        }
    }

    private void addTotalRow(PdfPTable table, String label, String value, Font font) {
        PdfPCell c1 = new PdfPCell(new Phrase(label, font));
        c1.setBorder(0);
        c1.setPadding(4);
        c1.setHorizontalAlignment(Element.ALIGN_RIGHT);
        PdfPCell c2 = new PdfPCell(new Phrase(value, font));
        c2.setBorder(0);
        c2.setPadding(4);
        c2.setHorizontalAlignment(Element.ALIGN_RIGHT);
        table.addCell(c1);
        table.addCell(c2);
    }
}
