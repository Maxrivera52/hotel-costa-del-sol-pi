package com.utp.hotelcostadelsol.dao;

import com.utp.hotelcostadelsol.model.dto.ComprobanteDTO;

import java.util.List;
import java.util.Optional;

/**
 * Contrato de persistencia de los comprobantes de pago emitidos (Boletas y Facturas).
 */
public interface IComprobanteDAO {

    /**
     * Guarda el comprobante asignandole el siguiente numero correlativo de su serie.
     *
     * @return el mismo comprobante con su identificador, numero y fecha de emision definitivos
     */
    ComprobanteDTO save(ComprobanteDTO comprobante);

    Optional<ComprobanteDTO> findById(int idComprobante);

    /** Todos los comprobantes emitidos, del mas reciente al mas antiguo. */
    List<ComprobanteDTO> findAll();

    /** Comprobantes de las reservas cuyo titular es el cliente indicado. */
    List<ComprobanteDTO> findByCliente(int idCliente);
}
