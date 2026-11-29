package com.utp.hotelcostadelsol.bean;
import com.utp.hotelcostadelsol.config.ErrorSistema;
import com.utp.hotelcostadelsol.model.dto.PlatoRestauranteDTO;
import com.utp.hotelcostadelsol.service.CatalogoComercialService;
import jakarta.annotation.PostConstruct;
import jakarta.faces.view.ViewScoped;
import jakarta.inject.Named;
import org.apache.commons.lang3.StringUtils;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * Managed Bean (@ViewScoped) para la carta gastronomica y filtros del Restaurante Paprika.
 */
@Named("restauranteBean")
@ViewScoped
public class RestauranteBean implements Serializable {
    private static final long serialVersionUID = 1L;

    private final CatalogoComercialService catalogoService = new CatalogoComercialService();

    private List<PlatoRestauranteDTO> listaPlatos = new ArrayList<>();
    private String categoriaActiva = "todos";
    private PlatoRestauranteDTO platoSeleccionado;

    @PostConstruct
    public void init() {
        ErrorSistema.cargar(() -> filtrarCategoria("todos"));
    }

    public void filtrarCategoria(String categoria) {
        this.categoriaActiva = StringUtils.isBlank(categoria) ? "todos" : categoria.trim().toLowerCase();
        this.listaPlatos = catalogoService.listarPlatosPorCategoria(this.categoriaActiva);
    }

    public void verDetalle(PlatoRestauranteDTO plato) {
        this.platoSeleccionado = plato;
    }

    public void cerrarDetalle() {
        this.platoSeleccionado = null;
    }

    public List<PlatoRestauranteDTO> getListaPlatos() { return listaPlatos; }
    public String getCategoriaActiva() { return categoriaActiva; }
    public PlatoRestauranteDTO getPlatoSeleccionado() { return platoSeleccionado; }
}
