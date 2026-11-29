package com.utp.hotelcostadelsol.dao;

import com.utp.hotelcostadelsol.model.dto.BloqueoHabitacionDTO;
import java.time.LocalDate;
import java.util.List;

/**
 * Contrato DAO para la gestion de bloqueos programados de habitaciones por intervalo de fechas.
 */
public interface IBloqueoHabitacionDAO {

    List<BloqueoHabitacionDTO> findAll();

    List<BloqueoHabitacionDTO> findActivos();

    boolean existeBloqueoEnRango(int idHabitacion, LocalDate checkin, LocalDate checkout);

    List<Integer> findHabitacionesBloqueadasEnRango(LocalDate checkin, LocalDate checkout);

    BloqueoHabitacionDTO save(BloqueoHabitacionDTO bloqueo);

    boolean desactivar(int idBloqueo);
}
