package com.utp.hotelcostadelsol.dao;

import com.utp.hotelcostadelsol.model.dto.ReservaDTO;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Contrato DAO (SOLID - Dependency Inversion Principle) para la persistencia de reservas.
 */
public interface IReservaDAO {

    List<ReservaDTO> findAll();

    Optional<ReservaDTO> findById(int idReserva);

    Optional<ReservaDTO> findByCodigo(String codigoReserva);

    Optional<ReservaDTO> findByClaveIdempotencia(String claveIdempotencia);

    List<ReservaDTO> findByEstado(String estado);

    List<ReservaDTO> findByFiltros(String estado, LocalDate desde, LocalDate hasta, String textoBusqueda, Integer idCliente);

    boolean existeSolapamientoHabitacion(int idHabitacion, LocalDate checkin, LocalDate checkout, Integer excludeReservaId);

    int contarReservasSolapadasPorTipo(int idTipoHabitacion, LocalDate checkin, LocalDate checkout, Integer excludeReservaId);

    List<Integer> findHabitacionesOcupadasEnRango(LocalDate checkin, LocalDate checkout);

    /**
     * Toma un bloqueo de fila sobre la categoria dentro de la transaccion en curso, de modo que
     * las reservas simultaneas de un mismo tipo validen su cupo una despues de otra.
     */
    void bloquearTipoHabitacion(int idTipoHabitacion);

    ReservaDTO save(ReservaDTO reserva);

    boolean updateReserva(ReservaDTO reserva);

    boolean updateEstado(int idReserva, String nuevoEstado);

    boolean assignHabitacion(int idReserva, int idHabitacion, String numeroHabitacion);
}
