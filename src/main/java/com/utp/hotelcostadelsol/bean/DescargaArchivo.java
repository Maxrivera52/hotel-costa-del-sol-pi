package com.utp.hotelcostadelsol.bean;

import com.google.common.base.Preconditions;
import jakarta.faces.context.ExternalContext;
import jakarta.faces.context.FacesContext;
import org.apache.commons.lang3.StringUtils;

import java.io.IOException;
import java.io.OutputStream;
import java.time.LocalDate;

/**
 * Punto unico de la capa web para entregar un archivo generado (PDF o Excel) como descarga.
 * Todos los archivos salen con la fecha de descarga al final del nombre, en formato AAAA-MM-DD:
 * {@code Voucher_RES-2026-0001_2026-11-29.pdf}.
 * <p>
 * La accion que descarga debe ser un envio normal del formulario (sin {@code f:ajax}): una respuesta
 * ajax no puede entregar un archivo.
 */
public final class DescargaArchivo {

    static final String TIPO_PDF = "application/pdf";
    static final String TIPO_EXCEL = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

    private DescargaArchivo() {
        // Clase utilitaria no instanciable
    }

    /** Descarga un PDF llamado {@code <nombreBase>_<AAAA-MM-DD>.pdf}. */
    public static void pdf(String nombreBase, byte[] contenido) throws IOException {
        enviar(FacesContext.getCurrentInstance(), nombreArchivo(nombreBase, "pdf", LocalDate.now()), TIPO_PDF, contenido);
    }

    /** Descarga un libro Excel llamado {@code <nombreBase>_<AAAA-MM-DD>.xlsx}. */
    public static void excel(String nombreBase, byte[] contenido) throws IOException {
        enviar(FacesContext.getCurrentInstance(), nombreArchivo(nombreBase, "xlsx", LocalDate.now()), TIPO_EXCEL, contenido);
    }

    /**
     * Arma el nombre del archivo. El nombre base puede traer datos leidos de la base (codigo de reserva,
     * numero de comprobante), asi que se reemplaza todo caracter que pudiera romper la cabecera HTTP o
     * la ruta del archivo en el equipo del usuario.
     */
    static String nombreArchivo(String nombreBase, String extension, LocalDate fechaDescarga) {
        String limpio = StringUtils.strip(StringUtils.defaultString(nombreBase).replaceAll("[^A-Za-z0-9.-]+", "_"), "_.");
        Preconditions.checkArgument(StringUtils.isNotBlank(limpio), "El archivo a descargar necesita un nombre.");
        return limpio + "_" + fechaDescarga + "." + extension;
    }

    static void enviar(FacesContext fc, String nombreArchivo, String tipoContenido, byte[] contenido) throws IOException {
        Preconditions.checkNotNull(contenido, "No se genero el contenido del archivo.");
        Preconditions.checkArgument(contenido.length > 0, "El archivo generado esta vacio.");

        ExternalContext ec = fc.getExternalContext();
        ec.responseReset();
        ec.setResponseContentType(tipoContenido);
        ec.setResponseContentLength(contenido.length);
        ec.setResponseHeader("Content-Disposition", "attachment; filename=\"" + nombreArchivo + "\"");
        // responseReset() borra las cabeceras que puso SecurityFilter; se reponen las que aplican a un archivo
        ec.setResponseHeader("X-Content-Type-Options", "nosniff");
        ec.setResponseHeader("Cache-Control", "no-store, private");
        try (OutputStream out = ec.getResponseOutputStream()) {
            out.write(contenido);
            out.flush();
        }
        fc.responseComplete();
    }
}
