package com.utp.hotelcostadelsol.dao;

import com.utp.hotelcostadelsol.model.dto.ServicioAdicionalDTO;
import java.util.List;
import java.util.Optional;

/**
 * Contrato DAO (SOLID DIP) para el catalogo de servicios y amenidades adicionales.
 */
public interface IServicioAdicionalDAO {

    List<ServicioAdicionalDTO> findAllActivos();

    Optional<ServicioAdicionalDTO> findById(int idServicio);
}
