package com.utp.hotelcostadelsol.dao;

import com.utp.hotelcostadelsol.config.DatabaseConfig;
import com.utp.hotelcostadelsol.model.dto.AuditoriaDTO;
import com.utp.hotelcostadelsol.model.dto.ComprobanteDTO;
import com.utp.hotelcostadelsol.model.dto.PagoDTO;
import com.utp.hotelcostadelsol.model.dto.UsuarioDTO;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.time.LocalDate;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.params.provider.Arguments.arguments;

/**
 * Cuando la base de datos no responde, ningun DAO puede devolver datos de demostracion,
 * listas vacias ni "false": la falla debe propagarse como {@link DataAccessException}.
 */
class DaoSinDatosSimuladosTest {

    private static final LocalDate DESDE = LocalDate.of(2026, 12, 1);
    private static final LocalDate HASTA = LocalDate.of(2026, 12, 5);

    private MockedStatic<DatabaseConfig> databaseConfig;
    private SQLException fallaConexion;

    @BeforeEach
    void setUp() {
        fallaConexion = new SQLException("Connection refused");
        databaseConfig = Mockito.mockStatic(DatabaseConfig.class);
        databaseConfig.when(DatabaseConfig::getConnection).thenThrow(fallaConexion);
    }

    @AfterEach
    void tearDown() {
        databaseConfig.close();
    }

    static Stream<Arguments> operaciones() {
        return Stream.of(
                op("AuditoriaDAO.listarRecientes", () -> new AuditoriaDAO().listarRecientes(10)),
                op("AuditoriaDAO.registrarEvento", () -> new AuditoriaDAO().registrarEvento(eventoAuditoria())),

                op("BloqueoHabitacionDAO.findAll", () -> new BloqueoHabitacionDAO().findAll()),
                op("BloqueoHabitacionDAO.findActivos", () -> new BloqueoHabitacionDAO().findActivos()),
                op("BloqueoHabitacionDAO.existeBloqueoEnRango", () -> new BloqueoHabitacionDAO().existeBloqueoEnRango(1, DESDE, HASTA)),
                op("BloqueoHabitacionDAO.findHabitacionesBloqueadasEnRango", () -> new BloqueoHabitacionDAO().findHabitacionesBloqueadasEnRango(DESDE, HASTA)),
                op("BloqueoHabitacionDAO.desactivar", () -> new BloqueoHabitacionDAO().desactivar(1)),

                op("ComprobanteDAO.findById", () -> new ComprobanteDAO().findById(1)),
                op("ComprobanteDAO.findAll", () -> new ComprobanteDAO().findAll()),
                op("ComprobanteDAO.findByCliente", () -> new ComprobanteDAO().findByCliente(3)),
                op("ComprobanteDAO.save", () -> new ComprobanteDAO().save(comprobante())),

                op("ConsultaContactoDAO.findAll", () -> new ConsultaContactoDAO().findAll()),
                op("ConsultaContactoDAO.updateEstado", () -> new ConsultaContactoDAO().updateEstado(1, "ATENDIDA")),

                op("EstanciaDAO.findAll", () -> new EstanciaDAO().findAll()),
                op("EstanciaDAO.findByReserva", () -> new EstanciaDAO().findByReserva(1)),
                op("EstanciaDAO.registrarCheckout", () -> new EstanciaDAO().registrarCheckout(1, BigDecimal.TEN, "ok", 2)),

                op("HabitacionDAO.findAll", () -> new HabitacionDAO().findAll()),
                op("HabitacionDAO.findById", () -> new HabitacionDAO().findById(1)),
                op("HabitacionDAO.findByFiltro", () -> new HabitacionDAO().findByFiltro("DISPONIBLE", 1)),
                op("HabitacionDAO.existsByNumero", () -> new HabitacionDAO().existsByNumero("101", null)),
                op("HabitacionDAO.updateEstado", () -> new HabitacionDAO().updateEstado(1, "MANTENIMIENTO")),
                op("HabitacionDAO.updateActivo", () -> new HabitacionDAO().updateActivo(1, false)),
                op("HabitacionDAO.contarPorEstado", () -> new HabitacionDAO().contarPorEstado()),

                op("HuespedEstanciaDAO.findByEstancia", () -> new HuespedEstanciaDAO().findByEstancia(1)),
                op("HuespedEstanciaDAO.findByReserva", () -> new HuespedEstanciaDAO().findByReserva(1)),

                op("PagoDAO.findAll", () -> new PagoDAO().findAll()),
                op("PagoDAO.findByReserva", () -> new PagoDAO().findByReserva(1)),
                op("PagoDAO.existeNumeroOperacion", () -> new PagoDAO().existeNumeroOperacion("OP-908123")),
                op("PagoDAO.sumarPagosVerificados", () -> new PagoDAO().sumarPagosVerificados(1)),
                op("PagoDAO.save", () -> new PagoDAO().save(pago())),

                op("PaqueteDAO.findAllActivos", () -> new PaqueteDAO().findAllActivos()),
                op("PaqueteDAO.findById", () -> new PaqueteDAO().findById(1)),
                op("PaqueteDAO.findByCodigo", () -> new PaqueteDAO().findByCodigo("matrimonial")),

                op("PlatoRestauranteDAO.findAllActivos", () -> new PlatoRestauranteDAO().findAllActivos()),
                op("PlatoRestauranteDAO.findByCategoria", () -> new PlatoRestauranteDAO().findByCategoria("desayunos")),

                op("ReservaDAO.findAll", () -> new ReservaDAO().findAll()),
                op("ReservaDAO.findById", () -> new ReservaDAO().findById(1)),
                op("ReservaDAO.findByCodigo", () -> new ReservaDAO().findByCodigo("WYN-2026-A102BC")),
                op("ReservaDAO.findByClaveIdempotencia", () -> new ReservaDAO().findByClaveIdempotencia("clave-1")),
                op("ReservaDAO.findByEstado", () -> new ReservaDAO().findByEstado("CONFIRMADA")),
                op("ReservaDAO.findByFiltros", () -> new ReservaDAO().findByFiltros("CONFIRMADA", DESDE, HASTA, "joel", 3)),
                op("ReservaDAO.existeSolapamientoHabitacion", () -> new ReservaDAO().existeSolapamientoHabitacion(1, DESDE, HASTA, null)),
                op("ReservaDAO.contarReservasSolapadasPorTipo", () -> new ReservaDAO().contarReservasSolapadasPorTipo(1, DESDE, HASTA, null)),
                op("ReservaDAO.findHabitacionesOcupadasEnRango", () -> new ReservaDAO().findHabitacionesOcupadasEnRango(DESDE, HASTA)),
                op("ReservaDAO.bloquearTipoHabitacion", () -> new ReservaDAO().bloquearTipoHabitacion(1)),
                op("ReservaDAO.updateEstado", () -> new ReservaDAO().updateEstado(1, "CANCELADA")),
                op("ReservaDAO.assignHabitacion", () -> new ReservaDAO().assignHabitacion(1, 2, "102")),

                op("ReservaServicioDetalleDAO.findByReserva", () -> new ReservaServicioDetalleDAO().findByReserva(1)),
                op("ReservaServicioDetalleDAO.deleteByReserva", () -> new ReservaServicioDetalleDAO().deleteByReserva(1)),

                op("ServicioAdicionalDAO.findAllActivos", () -> new ServicioAdicionalDAO().findAllActivos()),
                op("ServicioAdicionalDAO.findById", () -> new ServicioAdicionalDAO().findById(1)),

                op("TipoHabitacionDAO.findAll", () -> new TipoHabitacionDAO().findAll()),
                op("TipoHabitacionDAO.findAllIncludingInactive", () -> new TipoHabitacionDAO().findAllIncludingInactive()),
                op("TipoHabitacionDAO.findById", () -> new TipoHabitacionDAO().findById(1)),
                op("TipoHabitacionDAO.existsByCodigo", () -> new TipoHabitacionDAO().existsByCodigo("simple", null)),

                op("UsuarioDAO.validarCredenciales", () -> new UsuarioDAO().validarCredenciales("admin", "admin123")),
                op("UsuarioDAO.findById", () -> new UsuarioDAO().findById(1)),
                op("UsuarioDAO.findIdByIdentificador", () -> new UsuarioDAO().findIdByIdentificador("admin")),
                op("UsuarioDAO.findAll", () -> new UsuarioDAO().findAll()),
                op("UsuarioDAO.findByFiltro", () -> new UsuarioDAO().findByFiltro("", null, "ACTIVO")),
                op("UsuarioDAO.existsByEmail", () -> new UsuarioDAO().existsByEmail("a@b.pe", null)),
                op("UsuarioDAO.existsByUsername", () -> new UsuarioDAO().existsByUsername("admin", null)),
                op("UsuarioDAO.existsByDocumento", () -> new UsuarioDAO().existsByDocumento("70112233", null)),
                op("UsuarioDAO.crearUsuarioConRol", () -> new UsuarioDAO().crearUsuarioConRol(usuarioNuevo(), "hash")),
                op("UsuarioDAO.actualizarPerfil", () -> new UsuarioDAO().actualizarPerfil(usuarioExistente())),
                op("UsuarioDAO.actualizarPassword", () -> new UsuarioDAO().actualizarPassword(1, "hash")),
                op("UsuarioDAO.actualizarEstadoUsuario", () -> new UsuarioDAO().actualizarEstadoUsuario(1, "INACTIVO")),
                op("UsuarioDAO.actualizarRolUsuario", () -> new UsuarioDAO().actualizarRolUsuario(1, 2))
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("operaciones")
    void shouldPropagateDatabaseFailureInsteadOfDemoData(String nombre, Executable operacion) {
        DataAccessException error = assertThrows(DataAccessException.class, operacion);

        assertSame(fallaConexion, error.getCause(), "La causa tecnica debe conservarse para el registro de errores");
    }

    private static Arguments op(String nombre, Executable operacion) {
        return arguments(nombre, operacion);
    }

    private static AuditoriaDTO eventoAuditoria() {
        AuditoriaDTO evento = new AuditoriaDTO();
        evento.setIdUsuario(1);
        evento.setModulo("SEGURIDAD");
        evento.setAccion("PRUEBA");
        evento.setDescripcion("Evento de prueba");
        evento.setIpAddress("10.0.0.1");
        return evento;
    }

    private static ComprobanteDTO comprobante() {
        ComprobanteDTO comprobante = new ComprobanteDTO();
        comprobante.setIdPago(1);
        comprobante.setIdReserva(1);
        comprobante.setTipo(ComprobanteDTO.TIPO_BOLETA);
        comprobante.setSerie(ComprobanteDTO.SERIE_BOLETA);
        comprobante.setTotal(new BigDecimal("118.00"));
        return comprobante;
    }

    private static PagoDTO pago() {
        PagoDTO pago = new PagoDTO();
        pago.setIdReserva(1);
        pago.setMonto(new BigDecimal("100.00"));
        pago.setMetodoPago("EFECTIVO_VENTANILLA");
        return pago;
    }

    private static UsuarioDTO usuarioNuevo() {
        UsuarioDTO usuario = new UsuarioDTO(0, 3, "ROLE_CLIENTE", "Cliente Huesped", "nuevo", "Cliente Nuevo", "nuevo@correo.pe", "ACTIVO");
        usuario.setTelefono("999888777");
        return usuario;
    }

    private static UsuarioDTO usuarioExistente() {
        UsuarioDTO usuario = usuarioNuevo();
        usuario.setIdUsuario(5);
        return usuario;
    }
}
