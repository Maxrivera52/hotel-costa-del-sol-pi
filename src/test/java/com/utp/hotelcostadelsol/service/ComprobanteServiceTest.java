package com.utp.hotelcostadelsol.service;

import com.utp.hotelcostadelsol.dao.IComprobanteDAO;
import com.utp.hotelcostadelsol.dao.IUsuarioDAO;
import com.utp.hotelcostadelsol.model.dto.ComprobanteDTO;
import com.utp.hotelcostadelsol.model.dto.DatosComprobante;
import com.utp.hotelcostadelsol.model.dto.PagoDTO;
import com.utp.hotelcostadelsol.model.dto.ReservaDTO;
import com.utp.hotelcostadelsol.model.dto.UsuarioDTO;
import com.utp.hotelcostadelsol.security.Rol;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Pruebas de la emision y consulta de comprobantes almacenados (Boleta / Factura por cada pago verificado).
 */
@ExtendWith(MockitoExtension.class)
class ComprobanteServiceTest {

    @Mock
    private IComprobanteDAO comprobanteDAO;

    @Mock
    private IUsuarioDAO usuarioDAO;

    private ComprobanteService comprobanteService;

    @BeforeEach
    void setUp() {
        comprobanteService = new ComprobanteService(comprobanteDAO, usuarioDAO);
    }

    private ReservaDTO reserva() {
        return new ReservaDTO(8, "WYN-2026-C008AA", 3, "Joel Cori Alarcon",
                2, "Habitacion Matrimonial Deluxe", 3, "201",
                LocalDate.of(2026, 12, 10), LocalDate.of(2026, 12, 12),
                2, new BigDecimal("360.00"), BigDecimal.ZERO, new BigDecimal("360.00"),
                "CONFIRMADA", "WEB", "");
    }

    private PagoDTO pago(String monto) {
        return new PagoDTO(21, 8, "WYN-2026-C008AA", new BigDecimal(monto),
                "TARJETA_CREDITO", "OP-555", "V.pdf", "VERIFICADO", 2, LocalDateTime.of(2026, 12, 1, 10, 30));
    }

    private UsuarioDTO cliente(int id, String nombre, String documento) {
        UsuarioDTO u = new UsuarioDTO(id, Rol.ROLE_CLIENTE.getIdRol(), Rol.ROLE_CLIENTE.getCodigo(),
                Rol.ROLE_CLIENTE.getNombre(), "cliente" + id, nombre, "cliente" + id + "@correo.pe", "ACTIVO");
        u.setDocumentoTipo("DNI");
        u.setDocumentoNumero(documento);
        return u;
    }

    private UsuarioDTO recepcionista() {
        return new UsuarioDTO(2, Rol.ROLE_RECEPCION.getIdRol(), Rol.ROLE_RECEPCION.getCodigo(),
                Rol.ROLE_RECEPCION.getNombre(), "recepcion", "Miguel Suarez", "recepcion@correo.pe", "ACTIVO");
    }

    private ComprobanteDTO comprobanteDeCliente(int idComprobante, int idCliente) {
        ComprobanteDTO c = new ComprobanteDTO();
        c.setIdComprobante(idComprobante);
        c.setIdCliente(idCliente);
        c.setTipo(ComprobanteDTO.TIPO_BOLETA);
        return c;
    }

    private ComprobanteDTO capturarGuardado() {
        ArgumentCaptor<ComprobanteDTO> captor = ArgumentCaptor.forClass(ComprobanteDTO.class);
        verify(comprobanteDAO).save(captor.capture());
        return captor.getValue();
    }

    @Test
    @DisplayName("La boleta de un pago guarda los datos del cliente y desglosa el IGV incluido en el importe")
    void shouldStoreBoletaWithClientSnapshotAndIgvBreakdown() {
        when(usuarioDAO.findById(3)).thenReturn(Optional.of(cliente(3, "Joel Cori Alarcon", "70334455")));
        when(comprobanteDAO.save(any())).thenAnswer(inv -> inv.getArgument(0));

        ComprobanteDTO emitido = comprobanteService.emitir(reserva(), pago("240.00"), DatosComprobante.boleta(), 2);

        ComprobanteDTO guardado = capturarGuardado();
        assertSame(guardado, emitido);
        assertEquals(ComprobanteDTO.TIPO_BOLETA, guardado.getTipo());
        assertEquals("B001", guardado.getSerie());
        assertEquals(21, guardado.getIdPago());
        assertEquals(8, guardado.getIdReserva());
        assertEquals("Joel Cori Alarcon", guardado.getReceptorNombre());
        assertEquals("DNI", guardado.getReceptorDocumentoTipo());
        assertEquals("70334455", guardado.getReceptorDocumentoNumero());
        assertEquals(new BigDecimal("203.39"), guardado.getValorVenta());
        assertEquals(new BigDecimal("36.61"), guardado.getIgv());
        assertEquals(new BigDecimal("240.00"), guardado.getTotal());
        assertEquals(2, guardado.getIdUsuarioEmisor());
        assertTrue(guardado.getDescripcion().contains("WYN-2026-C008AA"), guardado.getDescripcion());
    }

    @Test
    @DisplayName("El valor de venta mas el IGV siempre suman exactamente el importe pagado")
    void shouldKeepValueAndIgvAddingUpToThePaidAmount() {
        when(usuarioDAO.findById(3)).thenReturn(Optional.of(cliente(3, "Joel Cori Alarcon", "70334455")));
        when(comprobanteDAO.save(any())).thenAnswer(inv -> inv.getArgument(0));

        comprobanteService.emitir(reserva(), pago("100.01"), DatosComprobante.boleta(), 2);

        ComprobanteDTO guardado = capturarGuardado();
        assertEquals(new BigDecimal("100.01"), guardado.getValorVenta().add(guardado.getIgv()));
    }

    @Test
    @DisplayName("La factura se emite a nombre de la empresa con su RUC, razon social y direccion fiscal")
    void shouldStoreFacturaWithCompanyData() {
        when(comprobanteDAO.save(any())).thenAnswer(inv -> inv.getArgument(0));

        comprobanteService.emitir(reserva(), pago("360.00"),
                DatosComprobante.factura(" 20123456789 ", " Inversiones Norte S.A.C. ", "Av. Balta 120, Chiclayo"), 2);

        ComprobanteDTO guardado = capturarGuardado();
        assertEquals(ComprobanteDTO.TIPO_FACTURA, guardado.getTipo());
        assertEquals("F001", guardado.getSerie());
        assertEquals("Inversiones Norte S.A.C.", guardado.getReceptorNombre());
        assertEquals("RUC", guardado.getReceptorDocumentoTipo());
        assertEquals("20123456789", guardado.getReceptorDocumentoNumero());
        assertEquals("Av. Balta 120, Chiclayo", guardado.getReceptorDireccion());
        assertEquals(new BigDecimal("305.08"), guardado.getValorVenta());
        assertEquals(new BigDecimal("54.92"), guardado.getIgv());
    }

    @Test
    @DisplayName("No se emite factura con un RUC que no tenga 11 digitos")
    void shouldRejectFacturaWithInvalidRuc() {
        for (String rucInvalido : new String[]{null, "", "2012345678", "2012345678A", "201234567890"}) {
            IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                    () -> comprobanteService.emitir(reserva(), pago("360.00"),
                            DatosComprobante.factura(rucInvalido, "Inversiones Norte S.A.C.", null), 2));
            assertTrue(error.getMessage().contains("RUC"), error.getMessage());
        }
        verify(comprobanteDAO, never()).save(any());
    }

    @Test
    @DisplayName("No se emite factura sin razon social")
    void shouldRejectFacturaWithoutBusinessName() {
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> comprobanteService.emitir(reserva(), pago("360.00"),
                        DatosComprobante.factura("20123456789", "  ", null), 2));

        assertTrue(error.getMessage().toLowerCase().contains("razón social"), error.getMessage());
        verify(comprobanteDAO, never()).save(any());
    }

    @Test
    @DisplayName("Si el cliente no tiene documento registrado la boleta lo indica en lugar de inventarlo")
    void shouldMarkBoletaWhenClientHasNoDocument() {
        when(usuarioDAO.findById(3)).thenReturn(Optional.of(cliente(3, "Joel Cori Alarcon", " ")));
        when(comprobanteDAO.save(any())).thenAnswer(inv -> inv.getArgument(0));

        comprobanteService.emitir(reserva(), pago("240.00"), DatosComprobante.boleta(), 2);

        ComprobanteDTO guardado = capturarGuardado();
        assertEquals("SIN DOCUMENTO", guardado.getReceptorDocumentoNumero());
        assertNull(guardado.getReceptorDireccion());
    }

    @Test
    @DisplayName("Un cliente descarga los comprobantes de sus propias reservas")
    void shouldLetClientDownloadOwnComprobante() {
        ComprobanteDTO propio = comprobanteDeCliente(40, 3);
        when(comprobanteDAO.findById(40)).thenReturn(Optional.of(propio));

        assertSame(propio, comprobanteService.obtenerParaDescarga(40, cliente(3, "Joel Cori Alarcon", "70334455")));
    }

    @Test
    @DisplayName("Un cliente no puede descargar el comprobante de la reserva de otra persona")
    void shouldDenyClientDownloadingSomeoneElsesComprobante() {
        when(comprobanteDAO.findById(41)).thenReturn(Optional.of(comprobanteDeCliente(41, 4)));

        assertThrows(SecurityException.class,
                () -> comprobanteService.obtenerParaDescarga(41, cliente(3, "Joel Cori Alarcon", "70334455")));
    }

    @Test
    @DisplayName("El personal operativo descarga el comprobante de cualquier reserva")
    void shouldLetStaffDownloadAnyComprobante() {
        ComprobanteDTO ajeno = comprobanteDeCliente(41, 4);
        when(comprobanteDAO.findById(41)).thenReturn(Optional.of(ajeno));

        assertSame(ajeno, comprobanteService.obtenerParaDescarga(41, recepcionista()));
    }

    @Test
    @DisplayName("Sin sesion no se entrega ningun comprobante ni se consulta la base de datos")
    void shouldDenyDownloadWithoutSession() {
        assertThrows(SecurityException.class, () -> comprobanteService.obtenerParaDescarga(41, null));

        verify(comprobanteDAO, never()).findById(anyInt());
    }

    @Test
    @DisplayName("Un comprobante inexistente se informa como no encontrado")
    void shouldReportMissingComprobante() {
        when(comprobanteDAO.findById(99)).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class,
                () -> comprobanteService.obtenerParaDescarga(99, recepcionista()));
    }

    @Test
    @DisplayName("El cliente solo ve sus comprobantes; el personal operativo ve todos")
    void shouldListComprobantesAccordingToRole() {
        List<ComprobanteDTO> delCliente = List.of(comprobanteDeCliente(40, 3));
        List<ComprobanteDTO> todos = List.of(comprobanteDeCliente(40, 3), comprobanteDeCliente(41, 4));
        when(comprobanteDAO.findByCliente(3)).thenReturn(delCliente);
        when(comprobanteDAO.findAll()).thenReturn(todos);

        assertEquals(delCliente, comprobanteService.listarVisiblesPara(cliente(3, "Joel Cori Alarcon", "70334455")));
        assertEquals(todos, comprobanteService.listarVisiblesPara(recepcionista()));
        assertTrue(comprobanteService.listarVisiblesPara(null).isEmpty());
    }
}
