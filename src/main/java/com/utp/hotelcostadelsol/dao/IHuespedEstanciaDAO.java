package com.utp.hotelcostadelsol.dao;

import com.utp.hotelcostadelsol.model.dto.HuespedEstanciaDTO;
import java.util.List;

/**
 * Contrato DAO para gestionar el registro de huesped titular y acompanantes por estancia (RI04).
 */
public interface IHuespedEstanciaDAO {

    List<HuespedEstanciaDTO> findByEstancia(int idEstancia);

    List<HuespedEstanciaDTO> findByReserva(int idReserva);

    HuespedEstanciaDTO save(HuespedEstanciaDTO huesped);
}
