package com.utp.hotelcostadelsol.dao;

import com.utp.hotelcostadelsol.model.dto.ReservaServicioDetalleDTO;
import java.util.List;

/**
 * Contrato DAO (SOLID DIP) para los servicios adicionales contratados por reserva.
 */
public interface IReservaServicioDetalleDAO {

    List<ReservaServicioDetalleDTO> findByReserva(int idReserva);

    ReservaServicioDetalleDTO save(ReservaServicioDetalleDTO detalle);

    boolean deleteByReserva(int idReserva);
}
