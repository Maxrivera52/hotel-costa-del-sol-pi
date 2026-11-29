package com.utp.hotelcostadelsol.dao;

import com.utp.hotelcostadelsol.model.dto.TipoHabitacionDTO;
import java.util.List;
import java.util.Optional;

/**
 * Contrato de acceso a datos (Principio SOLID de Inversión de Dependencias - DIP)
 * para el catálogo de categorías de habitación.
 */
public interface ITipoHabitacionDAO {

    List<TipoHabitacionDTO> findAll();

    List<TipoHabitacionDTO> findAllIncludingInactive();

    Optional<TipoHabitacionDTO> findById(int idTipo);

    boolean existsByCodigo(String codigo, Integer excludeIdTipo);

    TipoHabitacionDTO save(TipoHabitacionDTO tipo);

    boolean update(TipoHabitacionDTO tipo);
}
