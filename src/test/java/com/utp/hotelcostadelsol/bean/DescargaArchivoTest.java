package com.utp.hotelcostadelsol.bean;

import jakarta.faces.context.ExternalContext;
import jakarta.faces.context.FacesContext;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Pruebas de la descarga de archivos: todos los PDF y Excel del aplicativo salen con la fecha de
 * descarga en el nombre y con las cabeceras que el filtro de seguridad habia puesto en la respuesta.
 */
class DescargaArchivoTest {

    private static final LocalDate FECHA = LocalDate.of(2026, 11, 29);

    @Test
    @DisplayName("El nombre termina con la fecha de descarga en formato AAAA-MM-DD y la extension")
    void shouldAppendIsoDateAndExtension() {
        assertEquals("Voucher_RES-2026-0001_2026-11-29.pdf",
                DescargaArchivo.nombreArchivo("Voucher_RES-2026-0001", "pdf", FECHA));
        assertEquals("Inventario_Habitaciones_CostaDelSol_2026-11-29.xlsx",
                DescargaArchivo.nombreArchivo("Inventario_Habitaciones_CostaDelSol", "xlsx", FECHA));
    }

    @Test
    @DisplayName("El dia y el mes de un digito se completan con cero")
    void shouldPadSingleDigitMonthAndDay() {
        assertEquals("Boleta_B001-000007_2027-01-05.pdf",
                DescargaArchivo.nombreArchivo("Boleta_B001-000007", "pdf", LocalDate.of(2027, 1, 5)));
    }

    @Test
    @DisplayName("Los caracteres que romperian la cabecera o la ruta del archivo se reemplazan")
    void shouldReplaceCharactersUnsafeForHeaderOrPath() {
        assertEquals("Boleta_B001_000007_x_y_2026-11-29.pdf",
                DescargaArchivo.nombreArchivo("Boleta_B001/000007\"x\r\ny", "pdf", FECHA));
        assertEquals("Reporte_Ocupacion_2026-11-29.xlsx",
                DescargaArchivo.nombreArchivo("  Reporte Ocupacion  ", "xlsx", FECHA));
    }

    @Test
    @DisplayName("Un nombre vacio se rechaza en lugar de descargar un archivo sin nombre")
    void shouldRejectBlankName() {
        assertThrows(IllegalArgumentException.class, () -> DescargaArchivo.nombreArchivo("  ", "pdf", FECHA));
        assertThrows(IllegalArgumentException.class, () -> DescargaArchivo.nombreArchivo("///", "pdf", FECHA));
    }

    @Test
    @DisplayName("Envia el archivo como adjunto, repone las cabeceras de seguridad y cierra la respuesta")
    void shouldSendAttachmentWithSecurityHeadersAndCompleteResponse() throws Exception {
        FacesContext fc = mock(FacesContext.class);
        ExternalContext ec = mock(ExternalContext.class);
        ByteArrayOutputStream salida = new ByteArrayOutputStream();
        when(fc.getExternalContext()).thenReturn(ec);
        when(ec.getResponseOutputStream()).thenReturn(salida);
        byte[] contenido = {1, 2, 3, 4};

        DescargaArchivo.enviar(fc, "Voucher_RES-1_2026-11-29.pdf", DescargaArchivo.TIPO_PDF, contenido);

        var orden = inOrder(ec, fc);
        orden.verify(ec).responseReset();
        orden.verify(ec).setResponseContentType("application/pdf");
        orden.verify(ec).getResponseOutputStream();
        orden.verify(fc).responseComplete();
        verify(ec).setResponseContentLength(4);
        verify(ec).setResponseHeader("Content-Disposition", "attachment; filename=\"Voucher_RES-1_2026-11-29.pdf\"");
        verify(ec).setResponseHeader("X-Content-Type-Options", "nosniff");
        verify(ec).setResponseHeader("Cache-Control", "no-store, private");
        assertArrayEquals(contenido, salida.toByteArray());
    }

    @Test
    @DisplayName("Sin contenido no se toca la respuesta: la pagina puede mostrar el error")
    void shouldNotTouchResponseWithoutContent() {
        FacesContext fc = mock(FacesContext.class);
        ExternalContext ec = mock(ExternalContext.class);
        when(fc.getExternalContext()).thenReturn(ec);

        assertThrows(IllegalArgumentException.class,
                () -> DescargaArchivo.enviar(fc, "x_2026-11-29.pdf", DescargaArchivo.TIPO_PDF, new byte[0]));
        assertThrows(NullPointerException.class,
                () -> DescargaArchivo.enviar(fc, "x_2026-11-29.pdf", DescargaArchivo.TIPO_PDF, null));

        verify(ec, never()).responseReset();
        verify(fc, never()).responseComplete();
    }
}
