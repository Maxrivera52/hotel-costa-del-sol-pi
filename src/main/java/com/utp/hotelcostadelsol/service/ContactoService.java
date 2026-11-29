package com.utp.hotelcostadelsol.service;

import com.google.common.base.Preconditions;
import com.utp.hotelcostadelsol.dao.AuditoriaDAO;
import com.utp.hotelcostadelsol.dao.ConsultaContactoDAO;
import com.utp.hotelcostadelsol.dao.IAuditoriaDAO;
import com.utp.hotelcostadelsol.dao.IConsultaContactoDAO;
import com.utp.hotelcostadelsol.model.dto.AuditoriaDTO;
import com.utp.hotelcostadelsol.model.dto.ConsultaContactoDTO;
import org.apache.commons.lang3.StringUtils;

import java.util.List;

/**
 * Servicio de negocio para registrar y atender consultas de contacto y cotizacion personalizada.
 */
public class ContactoService {

    private final IConsultaContactoDAO consultaContactoDAO;
    private final IAuditoriaDAO auditoriaDAO;

    public ContactoService() {
        this(new ConsultaContactoDAO(), new AuditoriaDAO());
    }

    public ContactoService(IConsultaContactoDAO consultaContactoDAO, IAuditoriaDAO auditoriaDAO) {
        this.consultaContactoDAO = Preconditions.checkNotNull(consultaContactoDAO, "IConsultaContactoDAO requerido");
        this.auditoriaDAO = Preconditions.checkNotNull(auditoriaDAO, "IAuditoriaDAO requerido");
    }

    public ConsultaContactoDTO registrarConsulta(ConsultaContactoDTO consulta) {
        Preconditions.checkNotNull(consulta, "Los datos de la consulta son obligatorios.");
        Preconditions.checkArgument(StringUtils.isNotBlank(consulta.getNombreCompleto()),
                "El nombre completo es obligatorio.");
        Preconditions.checkArgument(ValidadorCampos.esCorreoValido(consulta.getEmail()),
                "Debe ingresar un correo electrónico válido.");
        Preconditions.checkArgument(ValidadorCampos.esTelefonoValido(consulta.getTelefono()),
                "Debe ingresar un número telefónico válido (7 a 15 dígitos).");

        if (consulta.getNumeroHuespedes() == null || consulta.getNumeroHuespedes() < 1) {
            consulta.setNumeroHuespedes(1);
        }
        if (consulta.getFechaCheckin() != null && consulta.getFechaCheckout() != null) {
            Preconditions.checkArgument(consulta.getFechaCheckout().isAfter(consulta.getFechaCheckin()),
                    "La fecha tentativa de check-out debe ser posterior al check-in.");
        }

        consulta.setNombreCompleto(consulta.getNombreCompleto().trim());
        consulta.setEmail(consulta.getEmail().trim().toLowerCase());
        consulta.setTelefono(consulta.getTelefono().trim());
        consulta.setMensaje(StringUtils.trimToEmpty(consulta.getMensaje()));
        consulta.setEstado("PENDIENTE");

        ConsultaContactoDTO guardada = consultaContactoDAO.save(consulta);

        AuditoriaDTO audit = new AuditoriaDTO();
        audit.setIdUsuario(null);
        audit.setModulo("CONTACTO");
        audit.setAccion("REGISTRAR_CONTACTO");
        audit.setDescripcion("Consulta #" + guardada.getIdConsulta() + " registrada por "
                + guardada.getNombreCompleto() + " (" + guardada.getEmail() + ")");
        auditoriaDAO.registrarEvento(audit);

        return guardada;
    }

    public List<ConsultaContactoDTO> listarConsultas() {
        return consultaContactoDAO.findAll();
    }

    public boolean marcarAtendida(int idConsulta, Integer idUsuario) {
        Preconditions.checkArgument(idConsulta > 0, "ID de consulta inválido.");
        boolean ok = consultaContactoDAO.updateEstado(idConsulta, "ATENDIDA");
        if (ok) {
            AuditoriaDTO audit = new AuditoriaDTO();
            audit.setIdUsuario(idUsuario);
            audit.setModulo("CONTACTO");
            audit.setAccion("ATENDER_CONTACTO");
            audit.setDescripcion("Consulta de contacto #" + idConsulta + " marcada como ATENDIDA.");
            auditoriaDAO.registrarEvento(audit);
        }
        return ok;
    }
}
