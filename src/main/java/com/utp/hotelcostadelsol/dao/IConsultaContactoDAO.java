package com.utp.hotelcostadelsol.dao;

import com.utp.hotelcostadelsol.model.dto.ConsultaContactoDTO;
import java.util.List;

/**
 * Contrato DAO (SOLID DIP) para consultas y cotizaciones enviadas desde el formulario de Contacto.
 */
public interface IConsultaContactoDAO {

    ConsultaContactoDTO save(ConsultaContactoDTO consulta);

    List<ConsultaContactoDTO> findAll();

    boolean updateEstado(int idConsulta, String nuevoEstado);
}
