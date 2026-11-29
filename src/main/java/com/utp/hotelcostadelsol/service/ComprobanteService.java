package com.utp.hotelcostadelsol.service;

import com.google.common.base.Preconditions;
import com.utp.hotelcostadelsol.dao.ComprobanteDAO;
import com.utp.hotelcostadelsol.dao.IComprobanteDAO;
import com.utp.hotelcostadelsol.dao.IUsuarioDAO;
import com.utp.hotelcostadelsol.dao.UsuarioDAO;
import com.utp.hotelcostadelsol.model.FormatoFecha;
import com.utp.hotelcostadelsol.model.dto.ComprobanteDTO;
import com.utp.hotelcostadelsol.model.dto.DatosComprobante;
import com.utp.hotelcostadelsol.model.dto.PagoDTO;
import com.utp.hotelcostadelsol.model.dto.ReservaDTO;
import com.utp.hotelcostadelsol.model.dto.UsuarioDTO;
import com.utp.hotelcostadelsol.security.SesionUsuario;
import org.apache.commons.lang3.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Servicio de negocio de los comprobantes de pago: por cada pago verificado se emite y almacena una
 * Boleta de Venta o una Factura, que luego el cliente o el personal pueden descargar en PDF.
 */
public class ComprobanteService {

    private static final BigDecimal DIVISOR_IGV = new BigDecimal("1.18");
    private static final Pattern RUC_VALIDO = Pattern.compile("^\\d{11}$");
    private static final String SIN_DOCUMENTO = "SIN DOCUMENTO";
    private static final int LONGITUD_MAXIMA_DESCRIPCION = 255;

    private final IComprobanteDAO comprobanteDAO;
    private final IUsuarioDAO usuarioDAO;

    public ComprobanteService() {
        this(new ComprobanteDAO(), new UsuarioDAO());
    }

    public ComprobanteService(IComprobanteDAO comprobanteDAO, IUsuarioDAO usuarioDAO) {
        this.comprobanteDAO = Preconditions.checkNotNull(comprobanteDAO, "IComprobanteDAO requerido");
        this.usuarioDAO = Preconditions.checkNotNull(usuarioDAO, "IUsuarioDAO requerido");
    }

    /**
     * Comprueba que los datos indicados permiten emitir el comprobante solicitado.
     * Una Factura exige RUC de 11 digitos y razon social; una Boleta no requiere datos adicionales.
     *
     * @throws IllegalArgumentException si falta algun dato obligatorio de la Factura
     */
    public void validarDatos(DatosComprobante datos) {
        if (datos == null || !datos.esFactura()) {
            return;
        }
        String ruc = StringUtils.trimToEmpty(datos.ruc());
        Preconditions.checkArgument(RUC_VALIDO.matcher(ruc).matches(),
                "Para emitir Factura debe ingresar un RUC válido de 11 dígitos.");
        Preconditions.checkArgument(StringUtils.isNotBlank(datos.razonSocial()),
                "Para emitir Factura debe ingresar la razón social.");
    }

    /**
     * Emite y almacena el comprobante de un pago verificado. Los precios del hotel incluyen IGV,
     * por lo que el importe pagado se desglosa en valor de venta e IGV (18%).
     */
    public ComprobanteDTO emitir(ReservaDTO reserva, PagoDTO pago, DatosComprobante datos, int idEmisor) {
        Preconditions.checkNotNull(reserva, "La reserva es obligatoria para emitir el comprobante.");
        Preconditions.checkNotNull(pago, "El pago es obligatorio para emitir el comprobante.");
        Preconditions.checkArgument(pago.getMonto() != null && pago.getMonto().compareTo(BigDecimal.ZERO) > 0,
                "El importe del comprobante debe ser mayor a cero.");
        validarDatos(datos);

        ComprobanteDTO comprobante = new ComprobanteDTO();
        comprobante.setIdPago(pago.getIdPago());
        comprobante.setIdReserva(reserva.getIdReserva());
        comprobante.setCodigoReserva(reserva.getCodigoReserva());
        comprobante.setIdCliente(reserva.getIdCliente());

        if (datos != null && datos.esFactura()) {
            comprobante.setTipo(ComprobanteDTO.TIPO_FACTURA);
            comprobante.setSerie(ComprobanteDTO.SERIE_FACTURA);
            comprobante.setReceptorNombre(datos.razonSocial().trim());
            comprobante.setReceptorDocumentoTipo("RUC");
            comprobante.setReceptorDocumentoNumero(datos.ruc().trim());
            comprobante.setReceptorDireccion(StringUtils.trimToNull(datos.direccionFiscal()));
        } else {
            UsuarioDTO cliente = reserva.getIdCliente() != null
                    ? usuarioDAO.findById(reserva.getIdCliente()).orElse(null) : null;
            comprobante.setTipo(ComprobanteDTO.TIPO_BOLETA);
            comprobante.setSerie(ComprobanteDTO.SERIE_BOLETA);
            comprobante.setReceptorNombre(StringUtils.defaultIfBlank(
                    cliente != null ? cliente.getNombreCompleto() : null,
                    StringUtils.defaultIfBlank(reserva.getNombreCliente(), "Cliente")));
            boolean tieneDocumento = cliente != null && StringUtils.isNotBlank(cliente.getDocumentoNumero());
            comprobante.setReceptorDocumentoTipo(tieneDocumento
                    ? StringUtils.defaultIfBlank(cliente.getDocumentoTipo(), "DNI") : "DNI");
            comprobante.setReceptorDocumentoNumero(tieneDocumento ? cliente.getDocumentoNumero().trim() : SIN_DOCUMENTO);
        }

        BigDecimal total = pago.getMonto().setScale(2, RoundingMode.HALF_UP);
        BigDecimal valorVenta = total.divide(DIVISOR_IGV, 2, RoundingMode.HALF_UP);
        comprobante.setTotal(total);
        comprobante.setValorVenta(valorVenta);
        comprobante.setIgv(total.subtract(valorVenta));

        comprobante.setDescripcion(StringUtils.abbreviate(describir(reserva), LONGITUD_MAXIMA_DESCRIPCION));
        comprobante.setMetodoPago(pago.getMetodoPago());
        comprobante.setNumeroOperacion(pago.getNumeroOperacion());
        comprobante.setIdUsuarioEmisor(idEmisor);

        return comprobanteDAO.save(comprobante);
    }

    /**
     * Devuelve el comprobante solo si quien lo solicita puede verlo: el personal operativo accede a
     * cualquiera y un cliente unicamente a los de sus propias reservas.
     *
     * @throws SecurityException        si no hay sesion o el comprobante pertenece a otro cliente
     * @throws IllegalArgumentException si el comprobante no existe
     */
    public ComprobanteDTO obtenerParaDescarga(int idComprobante, UsuarioDTO solicitante) {
        if (solicitante == null) {
            throw new SecurityException("Inicie sesión para descargar el comprobante.");
        }
        ComprobanteDTO comprobante = comprobanteDAO.findById(idComprobante)
                .orElseThrow(() -> new IllegalArgumentException("El comprobante solicitado no existe."));
        boolean esTitular = comprobante.getIdCliente() != null
                && comprobante.getIdCliente() == solicitante.getIdUsuario();
        if (!SesionUsuario.esPersonalOperativo(solicitante) && !esTitular) {
            throw new SecurityException("Solo puede descargar comprobantes de sus propias reservas.");
        }
        return comprobante;
    }

    /** Comprobantes que el usuario puede ver: todos para el personal operativo, los propios para un cliente. */
    public List<ComprobanteDTO> listarVisiblesPara(UsuarioDTO usuario) {
        if (usuario == null) {
            return List.of();
        }
        return SesionUsuario.esPersonalOperativo(usuario)
                ? comprobanteDAO.findAll()
                : comprobanteDAO.findByCliente(usuario.getIdUsuario());
    }

    private String describir(ReservaDTO reserva) {
        StringBuilder sb = new StringBuilder("Servicio de hospedaje - Reserva ")
                .append(StringUtils.defaultString(reserva.getCodigoReserva()));
        if (StringUtils.isNotBlank(reserva.getNombreTipoHabitacion())) {
            sb.append(" - ").append(reserva.getNombreTipoHabitacion().trim());
        }
        if (reserva.getFechaCheckin() != null && reserva.getFechaCheckout() != null) {
            sb.append(" (").append(FormatoFecha.rango(reserva.getFechaCheckin(), reserva.getFechaCheckout())).append(")");
        }
        return sb.toString();
    }
}
