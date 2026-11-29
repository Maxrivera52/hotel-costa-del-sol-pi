package com.utp.hotelcostadelsol.dao;

import com.utp.hotelcostadelsol.model.dto.PlatoRestauranteDTO;
import java.util.List;

/**
 * Contrato DAO (SOLID DIP) para los platos de la carta del Restaurante Paprika.
 */
public interface IPlatoRestauranteDAO {

    List<PlatoRestauranteDTO> findAllActivos();

    List<PlatoRestauranteDTO> findByCategoria(String categoria);
}
