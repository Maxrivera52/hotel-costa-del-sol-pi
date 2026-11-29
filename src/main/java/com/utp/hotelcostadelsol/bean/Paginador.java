package com.utp.hotelcostadelsol.bean;

import com.utp.hotelcostadelsol.config.PaginacionConfig;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Controlador de paginacion reutilizable para tablas JSF en beans {@code @ViewScoped}.
 * Mantiene la lista completa y expone unicamente la porcion de la pagina activa.
 *
 * @param <T> tipo de elemento mostrado en la tabla
 */
public class Paginador<T> implements Serializable {

    private static final long serialVersionUID = 1L;

    private List<T> origen = Collections.emptyList();
    private int paginaActual = 1;
    private int tamanioPagina;

    public Paginador() {
        this(PaginacionConfig.getDefaultPageSize());
    }

    public Paginador(int tamanioPaginaInicial) {
        this.tamanioPagina = tamanioPaginaInicial > 0
                ? tamanioPaginaInicial
                : PaginacionConfig.getDefaultPageSize();
    }

    /**
     * Actualiza los datos manteniendo la pagina actual dentro del rango valido.
     */
    public void actualizar(List<T> datos) {
        this.origen = datos != null ? new ArrayList<>(datos) : Collections.emptyList();
        ajustarPaginaAlRango();
    }

    /**
     * Reemplaza los datos y reinicia la navegacion a la primera pagina.
     */
    public void reiniciar(List<T> datos) {
        this.origen = datos != null ? new ArrayList<>(datos) : Collections.emptyList();
        this.paginaActual = 1;
    }

    /**
     * Sublista serializable correspondiente a la pagina actual.
     */
    public List<T> getPagina() {
        if (origen.isEmpty()) {
            return Collections.emptyList();
        }
        ajustarPaginaAlRango();
        int desde = (paginaActual - 1) * tamanioPagina;
        int hasta = Math.min(desde + tamanioPagina, origen.size());
        return new ArrayList<>(origen.subList(desde, hasta));
    }

    public int getTotalRegistros() {
        return origen.size();
    }

    public int getTotalPaginas() {
        if (origen.isEmpty()) {
            return 1;
        }
        return (int) Math.ceil((double) origen.size() / tamanioPagina);
    }

    public int getPaginaActual() {
        ajustarPaginaAlRango();
        return paginaActual;
    }

    public int getTamanioPagina() {
        return tamanioPagina;
    }

    public void setTamanioPagina(int tamanioPagina) {
        if (tamanioPagina > 0 && tamanioPagina != this.tamanioPagina) {
            this.tamanioPagina = tamanioPagina;
            this.paginaActual = 1;
        }
    }

    public List<Integer> getOpcionesTamanio() {
        return PaginacionConfig.getPageSizeOptions();
    }

    public int getIndiceInicio() {
        if (origen.isEmpty()) {
            return 0;
        }
        return ((getPaginaActual() - 1) * tamanioPagina) + 1;
    }

    public int getIndiceFin() {
        if (origen.isEmpty()) {
            return 0;
        }
        return Math.min(getPaginaActual() * tamanioPagina, origen.size());
    }

    public boolean isTieneAnterior() {
        return getPaginaActual() > 1;
    }

    public boolean isTieneSiguiente() {
        return getPaginaActual() < getTotalPaginas();
    }

    public boolean isVacio() {
        return origen.isEmpty();
    }

    /**
     * Ventana deslizante de paginas centrada en la pagina actual.
     */
    public List<Integer> getPaginasVisibles() {
        int total = getTotalPaginas();
        int maxVisibles = PaginacionConfig.getMaxVisiblePages();
        int actual = getPaginaActual();

        int mitad = maxVisibles / 2;
        int inicio = Math.max(1, actual - mitad);
        int fin = Math.min(total, inicio + maxVisibles - 1);
        if (fin - inicio + 1 < maxVisibles) {
            inicio = Math.max(1, fin - maxVisibles + 1);
        }

        List<Integer> paginas = new ArrayList<>();
        for (int p = inicio; p <= fin; p++) {
            paginas.add(p);
        }
        return paginas;
    }

    public void primera() {
        this.paginaActual = 1;
    }

    public void anterior() {
        if (isTieneAnterior()) {
            this.paginaActual--;
        }
    }

    public void siguiente() {
        if (isTieneSiguiente()) {
            this.paginaActual++;
        }
    }

    public void ultima() {
        this.paginaActual = getTotalPaginas();
    }

    public void irAPagina(int pagina) {
        if (pagina <= 1) {
            this.paginaActual = 1;
        } else {
            this.paginaActual = Math.min(pagina, getTotalPaginas());
        }
    }

    private void ajustarPaginaAlRango() {
        int total = getTotalPaginas();
        if (paginaActual < 1) {
            paginaActual = 1;
        } else if (paginaActual > total) {
            paginaActual = total;
        }
    }
}
