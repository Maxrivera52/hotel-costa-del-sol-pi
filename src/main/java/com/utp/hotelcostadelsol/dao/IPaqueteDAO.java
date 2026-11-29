package com.utp.hotelcostadelsol.dao;

import com.utp.hotelcostadelsol.model.dto.PaqueteDTO;
import java.util.List;
import java.util.Optional;

/**
 * Contrato DAO (SOLID DIP) para los paquetes especiales y sus inclusiones.
 */
public interface IPaqueteDAO {

    List<PaqueteDTO> findAllActivos();

    Optional<PaqueteDTO> findById(int idPaquete);

    Optional<PaqueteDTO> findByCodigo(String codigo);
}
