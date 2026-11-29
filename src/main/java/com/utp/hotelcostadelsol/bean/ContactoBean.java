package com.utp.hotelcostadelsol.bean;
import com.utp.hotelcostadelsol.config.ErrorSistema;
import com.utp.hotelcostadelsol.model.dto.ConsultaContactoDTO;
import com.utp.hotelcostadelsol.model.dto.PaqueteDTO;
import com.utp.hotelcostadelsol.model.dto.TipoHabitacionDTO;
import com.utp.hotelcostadelsol.model.dto.UsuarioDTO;
import com.utp.hotelcostadelsol.security.SesionUsuario;
import com.utp.hotelcostadelsol.service.CatalogoComercialService;
import com.utp.hotelcostadelsol.service.ContactoService;
import com.utp.hotelcostadelsol.service.HabitacionService;
import com.utp.hotelcostadelsol.service.ValidadorCampos;
import jakarta.annotation.PostConstruct;
import jakarta.faces.application.FacesMessage;
import jakarta.faces.context.FacesContext;
import jakarta.faces.view.ViewScoped;
import jakarta.inject.Named;
import org.apache.commons.lang3.StringUtils;

import java.io.Serializable;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Managed Bean (@ViewScoped) para el formulario persistente de Contacto y gestion de solicitudes.
 */
@Named("contactoBean")
@ViewScoped
public class ContactoBean implements Serializable {
    private static final long serialVersionUID = 1L;

    private final ContactoService contactoService = new ContactoService();
    private final HabitacionService habitacionService = new HabitacionService();
    private final CatalogoComercialService catalogoService = new CatalogoComercialService();

    private ConsultaContactoDTO nuevaConsulta;
    private String fechaCheckinStr;
    private String fechaCheckoutStr;
    private List<TipoHabitacionDTO> listaTipos = new ArrayList<>();
    private List<PaqueteDTO> listaPaquetes = new ArrayList<>();
    private List<ConsultaContactoDTO> listaConsultas = new ArrayList<>();
    private final Paginador<ConsultaContactoDTO> paginadorConsultas = new Paginador<>();

    @PostConstruct
    public void init() {
        reiniciarFormulario();
        ErrorSistema.cargar(() -> {
            cargarCatalogos();
            preseleccionarDesdeUrl();
            cargarConsultas();
        });
    }

    private void reiniciarFormulario() {
        this.nuevaConsulta = new ConsultaContactoDTO();
        this.nuevaConsulta.setNumeroHuespedes(1);
        this.fechaCheckinStr = "";
        this.fechaCheckoutStr = "";
    }

    private void cargarCatalogos() {
        this.listaTipos = habitacionService.listarTipos();
        this.listaPaquetes = catalogoService.listarPaquetes();
    }

    private void preseleccionarDesdeUrl() {
        FacesContext fc = FacesContext.getCurrentInstance();
        if (fc == null || fc.getExternalContext() == null) {
            return;
        }
        Map<String, String> params = fc.getExternalContext().getRequestParameterMap();
        String codigoPaquete = params.get("paquete");
        if (StringUtils.isNotBlank(codigoPaquete)) {
            Optional<PaqueteDTO> opt = catalogoService.buscarPaquetePorCodigo(codigoPaquete);
            if (opt.isPresent()) {
                this.nuevaConsulta.setIdPaquete(opt.get().getIdPaquete());
                this.nuevaConsulta.setMensaje("Solicito información y cotización sobre el " + opt.get().getTitulo() + ".");
            }
        }
        String plato = params.get("plato");
        if (StringUtils.isNotBlank(plato)) {
            this.nuevaConsulta.setMensaje("Solicito reserva de mesa / información gastronómica para: " + plato.trim());
        }
    }

    public void cargarConsultas() {
        // La bandeja de consultas contiene datos personales: solo se carga para el personal operativo
        this.listaConsultas = SesionUsuario.esPersonalOperativo(obtenerUsuarioSesion())
                ? contactoService.listarConsultas()
                : new ArrayList<>();
        this.paginadorConsultas.actualizar(this.listaConsultas);
    }

    public void enviarConsulta() {
        try {
            nuevaConsulta.setFechaCheckin(
                    ValidadorCampos.parsearFechaIsoOpcional(fechaCheckinStr, "fecha de check-in"));
            nuevaConsulta.setFechaCheckout(
                    ValidadorCampos.parsearFechaIsoOpcional(fechaCheckoutStr, "fecha de check-out"));

            ConsultaContactoDTO guardada = contactoService.registrarConsulta(nuevaConsulta);
            agregarMensaje(FacesMessage.SEVERITY_INFO, "Consulta Registrada",
                    "¡Gracias " + guardada.getNombreCompleto() + "! Su solicitud #" + guardada.getIdConsulta()
                            + " ha sido registrada y nuestro equipo se comunicará pronto.");
            reiniciarFormulario();
            cargarConsultas();
        } catch (Exception e) {
            ErrorSistema.notificar("Error de Validación", e);
        }
    }

    public void limpiar() {
        reiniciarFormulario();
    }

    public void marcarAtendida(ConsultaContactoDTO consulta) {
        if (consulta == null || consulta.getIdConsulta() == null) {
            return;
        }
        UsuarioDTO sesion = obtenerUsuarioSesion();
        if (!SesionUsuario.esPersonalOperativo(sesion)) {
            agregarMensaje(FacesMessage.SEVERITY_ERROR, "Acceso Denegado (RBAC)",
                    "Solo el personal operativo puede gestionar las consultas.");
            return;
        }
        Integer idActor = sesion.getIdUsuario();
        if (contactoService.marcarAtendida(consulta.getIdConsulta(), idActor)) {
            agregarMensaje(FacesMessage.SEVERITY_INFO, "Consulta Atendida",
                    "La consulta #" + consulta.getIdConsulta() + " fue marcada como ATENDIDA.");
            cargarConsultas();
        }
    }

    private UsuarioDTO obtenerUsuarioSesion() {
        FacesContext fc = FacesContext.getCurrentInstance();
        if (fc == null || fc.getExternalContext() == null) {
            return null;
        }
        Object user = fc.getExternalContext().getSessionMap().get(LoginBean.SESSION_USER_KEY);
        return (user instanceof UsuarioDTO u) ? u : null;
    }

    private void agregarMensaje(FacesMessage.Severity sev, String resumen, String detalle) {
        FacesContext fc = FacesContext.getCurrentInstance();
        if (fc != null) {
            fc.addMessage(null, new FacesMessage(sev, resumen, detalle));
        }
    }

    public ConsultaContactoDTO getNuevaConsulta() { return nuevaConsulta; }
    public void setNuevaConsulta(ConsultaContactoDTO nuevaConsulta) { this.nuevaConsulta = nuevaConsulta; }
    public String getFechaCheckinStr() { return fechaCheckinStr; }
    public void setFechaCheckinStr(String fechaCheckinStr) { this.fechaCheckinStr = fechaCheckinStr; }
    public String getFechaCheckoutStr() { return fechaCheckoutStr; }
    public void setFechaCheckoutStr(String fechaCheckoutStr) { this.fechaCheckoutStr = fechaCheckoutStr; }
    public List<TipoHabitacionDTO> getListaTipos() { return listaTipos; }
    public List<PaqueteDTO> getListaPaquetes() { return listaPaquetes; }
    public List<ConsultaContactoDTO> getListaConsultas() { return listaConsultas; }
    public Paginador<ConsultaContactoDTO> getPaginadorConsultas() { return paginadorConsultas; }
}
