package com.utp.hotelcostadelsol.bean;
import com.utp.hotelcostadelsol.config.ErrorSistema;
import com.utp.hotelcostadelsol.model.dto.PaqueteDTO;
import com.utp.hotelcostadelsol.model.dto.ServicioAdicionalDTO;
import com.utp.hotelcostadelsol.service.CatalogoComercialService;
import jakarta.annotation.PostConstruct;
import jakarta.faces.view.ViewScoped;
import jakarta.inject.Named;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * Managed Bean (@ViewScoped) para exponer paquetes especiales y servicios adicionales del catalogo.
 */
@Named("paqueteBean")
@ViewScoped
public class PaqueteBean implements Serializable {
    private static final long serialVersionUID = 1L;

    private final CatalogoComercialService catalogoService = new CatalogoComercialService();

    private List<PaqueteDTO> listaPaquetes = new ArrayList<>();
    private List<ServicioAdicionalDTO> listaServicios = new ArrayList<>();
    private PaqueteDTO paqueteSeleccionado;

    @PostConstruct
    public void init() {
        ErrorSistema.cargar(this::cargarCatalogo);
    }

    public void cargarCatalogo() {
        this.listaPaquetes = catalogoService.listarPaquetes();
        this.listaServicios = catalogoService.listarServiciosAdicionales();
    }

    public void verDetalle(PaqueteDTO paquete) {
        this.paqueteSeleccionado = paquete;
    }

    public void cerrarDetalle() {
        this.paqueteSeleccionado = null;
    }

    public List<PaqueteDTO> getListaPaquetes() { return listaPaquetes; }
    public List<ServicioAdicionalDTO> getListaServicios() { return listaServicios; }
    public PaqueteDTO getPaqueteSeleccionado() { return paqueteSeleccionado; }
}
