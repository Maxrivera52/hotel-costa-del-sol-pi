package com.utp.hotelcostadelsol.bean;

import com.utp.hotelcostadelsol.config.PaginacionConfig;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class PaginadorTest {

    private List<String> generarLista(int cantidad) {
        List<String> items = new ArrayList<>();
        for (int i = 1; i <= cantidad; i++) {
            items.add("Item-" + i);
        }
        return items;
    }

    @Test
    void shouldLoadDefaultsFromUiProperties() {
        assertEquals(10, PaginacionConfig.getDefaultPageSize());
        assertEquals(5, PaginacionConfig.getCompactPageSize());
        assertEquals(5, PaginacionConfig.getMaxVisiblePages());
        assertEquals(200, PaginacionConfig.getMaxAuditoriaReciente());
        assertEquals(List.of(5, 10, 20, 50), PaginacionConfig.getPageSizeOptions());
    }

    @Test
    void shouldHandleEmptyListGracefully() {
        Paginador<String> pag = new Paginador<>();
        pag.actualizar(Collections.emptyList());

        assertTrue(pag.isVacio());
        assertEquals(0, pag.getTotalRegistros());
        assertEquals(1, pag.getTotalPaginas());
        assertEquals(1, pag.getPaginaActual());
        assertEquals(0, pag.getIndiceInicio());
        assertEquals(0, pag.getIndiceFin());
        assertFalse(pag.isTieneAnterior());
        assertFalse(pag.isTieneSiguiente());
        assertTrue(pag.getPagina().isEmpty());
        assertEquals(List.of(1), pag.getPaginasVisibles());
    }

    @Test
    void shouldPaginateExactAndInexactSizes() {
        Paginador<String> pag = new Paginador<>(10);
        pag.reiniciar(generarLista(25));

        assertFalse(pag.isVacio());
        assertEquals(25, pag.getTotalRegistros());
        assertEquals(3, pag.getTotalPaginas());
        assertEquals(1, pag.getIndiceInicio());
        assertEquals(10, pag.getIndiceFin());
        assertEquals(10, pag.getPagina().size());
        assertEquals("Item-1", pag.getPagina().get(0));
        assertEquals("Item-10", pag.getPagina().get(9));

        pag.siguiente();
        assertEquals(2, pag.getPaginaActual());
        assertEquals(11, pag.getIndiceInicio());
        assertEquals(20, pag.getIndiceFin());
        assertTrue(pag.isTieneAnterior());
        assertTrue(pag.isTieneSiguiente());

        pag.ultima();
        assertEquals(3, pag.getPaginaActual());
        assertEquals(21, pag.getIndiceInicio());
        assertEquals(25, pag.getIndiceFin());
        assertEquals(5, pag.getPagina().size());
        assertEquals("Item-25", pag.getPagina().get(4));
        assertFalse(pag.isTieneSiguiente());
    }

    @Test
    void shouldClampNavigationAtBoundaries() {
        Paginador<String> pag = new Paginador<>(5);
        pag.reiniciar(generarLista(12));

        pag.anterior();
        assertEquals(1, pag.getPaginaActual());

        pag.irAPagina(-5);
        assertEquals(1, pag.getPaginaActual());

        pag.irAPagina(999);
        assertEquals(3, pag.getPaginaActual());

        pag.siguiente();
        assertEquals(3, pag.getPaginaActual());

        pag.primera();
        assertEquals(1, pag.getPaginaActual());
    }

    @Test
    void shouldResetPageWhenChangingPageSize() {
        Paginador<String> pag = new Paginador<>(10);
        pag.reiniciar(generarLista(30));
        pag.irAPagina(3);
        assertEquals(3, pag.getPaginaActual());

        pag.setTamanioPagina(5);
        assertEquals(1, pag.getPaginaActual());
        assertEquals(6, pag.getTotalPaginas());
        assertEquals(5, pag.getPagina().size());

        // Invalid page size should be ignored
        pag.setTamanioPagina(0);
        assertEquals(5, pag.getTamanioPagina());
    }

    @Test
    void shouldPreserveOrAdjustCurrentPageOnActualizarAndResetOnReiniciar() {
        Paginador<String> pag = new Paginador<>(5);
        pag.reiniciar(generarLista(20));
        pag.irAPagina(4);
        assertEquals(4, pag.getPaginaActual());

        // Update with enough items preserves page 4
        pag.actualizar(generarLista(18));
        assertEquals(4, pag.getPaginaActual());

        // Update with fewer items clamps to last available page
        pag.actualizar(generarLista(8));
        assertEquals(2, pag.getPaginaActual());

        // Reiniciar always resets to page 1
        pag.reiniciar(generarLista(20));
        assertEquals(1, pag.getPaginaActual());
    }

    @Test
    void shouldComputeSlidingWindowForVisiblePages() {
        Paginador<String> pag = new Paginador<>(5);
        pag.reiniciar(generarLista(50)); // 10 pages, maxVisible = 5

        pag.irAPagina(1);
        assertEquals(List.of(1, 2, 3, 4, 5), pag.getPaginasVisibles());

        pag.irAPagina(5);
        assertEquals(List.of(3, 4, 5, 6, 7), pag.getPaginasVisibles());

        pag.irAPagina(10);
        assertEquals(List.of(6, 7, 8, 9, 10), pag.getPaginasVisibles());
    }
}
