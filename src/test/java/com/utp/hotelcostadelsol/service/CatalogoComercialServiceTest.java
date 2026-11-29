package com.utp.hotelcostadelsol.service;
import com.utp.hotelcostadelsol.dao.DataAccessException;
import com.utp.hotelcostadelsol.dao.IPaqueteDAO;
import com.utp.hotelcostadelsol.dao.IPlatoRestauranteDAO;
import com.utp.hotelcostadelsol.dao.IServicioAdicionalDAO;
import com.utp.hotelcostadelsol.model.dto.PaqueteDTO;
import com.utp.hotelcostadelsol.model.dto.PlatoRestauranteDTO;
import com.utp.hotelcostadelsol.model.dto.ServicioAdicionalDTO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Pruebas unitarias para CatalogoComercialService (paquetes, carta de restaurante, servicios y cache Guava).
 */
@ExtendWith(MockitoExtension.class)
class CatalogoComercialServiceTest {

    @Mock
    private IPaqueteDAO paqueteDAO;

    @Mock
    private IPlatoRestauranteDAO platoDAO;

    @Mock
    private IServicioAdicionalDAO servicioDAO;

    private CatalogoComercialService catalogoService;

    @BeforeEach
    void setUp() {
        catalogoService = new CatalogoComercialService(paqueteDAO, platoDAO, servicioDAO);
    }

    @Test
    @DisplayName("Debe listar paquetes con detalles y usar cache Guava hasta invalidarCache")
    void shouldListPackagesAndUseGuavaCache() {
        PaqueteDTO p1 = new PaqueteDTO(1, "matrimonial", "Paquete Matrimonial", "Romántico",
                new BigDecimal("850.00"), "Desde S/. 850", "Desc", "Nota", "PaqueteMatrimonial.jpg",
                true, List.of("2 noches en Suite Presidencial", "Cena romántica"));
        when(paqueteDAO.findAllActivos()).thenReturn(List.of(p1));

        List<PaqueteDTO> primera = catalogoService.listarPaquetes();
        List<PaqueteDTO> segunda = catalogoService.listarPaquetes();

        assertEquals(1, primera.size());
        assertEquals(2, primera.get(0).getDetalles().size());
        assertEquals(segunda, primera);
        verify(paqueteDAO, times(1)).findAllActivos();

        catalogoService.invalidarCache();
        catalogoService.listarPaquetes();
        verify(paqueteDAO, times(2)).findAllActivos();
    }

    @Test
    @DisplayName("Debe filtrar platos por categoria y retornar todos cuando la categoria es 'todos'")
    void shouldFilterDishesByCategory() {
        PlatoRestauranteDTO d1 = new PlatoRestauranteDTO(1, "desayuno-americano", "desayuno",
                "Desayuno Americano", "Desc", new BigDecimal("38.00"), "S/. 38.00", "Desayuno", "Nota", "img.jpg", true);
        PlatoRestauranteDTO d2 = new PlatoRestauranteDTO(3, "almuerzo-ejecutivo", "almuerzo",
                "Almuerzo Ejecutivo", "Desc", new BigDecimal("45.00"), "S/. 45.00", "Almuerzo", "Nota", "img2.jpg", true);

        when(platoDAO.findAllActivos()).thenReturn(List.of(d1, d2));
        when(platoDAO.findByCategoria("desayuno")).thenReturn(List.of(d1));

        List<PlatoRestauranteDTO> todos = catalogoService.listarPlatosPorCategoria("todos");
        List<PlatoRestauranteDTO> desayunos = catalogoService.listarPlatosPorCategoria("DESAYUNO");

        assertEquals(2, todos.size());
        assertEquals(1, desayunos.size());
        assertEquals("desayuno-americano", desayunos.get(0).getCodigo());
    }

    @Test
    @DisplayName("Debe listar servicios adicionales y buscar paquete por codigo y servicio por ID")
    void shouldFindCommercialItems() {
        PaqueteDTO p1 = new PaqueteDTO(1, "matrimonial", "Paquete Matrimonial", "Romántico",
                new BigDecimal("850.00"), "Desde S/. 850", "Desc", "Nota", "img.jpg", true, List.of());
        ServicioAdicionalDTO s1 = new ServicioAdicionalDTO(2, "spa", "Spa & Bienestar",
                "Masajes", new BigDecimal("150.00"), "sesión", "spa.png", true);

        when(paqueteDAO.findAllActivos()).thenReturn(List.of(p1));
        when(servicioDAO.findAllActivos()).thenReturn(List.of(s1));

        Optional<PaqueteDTO> paq = catalogoService.buscarPaquetePorCodigo("MATRIMONIAL");
        Optional<ServicioAdicionalDTO> srv = catalogoService.buscarServicioPorId(2);

        assertTrue(paq.isPresent());
        assertEquals("Paquete Matrimonial", paq.get().getTitulo());
        assertTrue(srv.isPresent());
        assertEquals(new BigDecimal("150.00"), srv.get().getPrecio());
    }

    @Test
    @DisplayName("Una falla de base de datos al cargar paquetes se propaga tal cual, sin envolverla la cache")
    void shouldPropagateDataAccessFailureWhenLoadingPackages() {
        DataAccessException falla = new DataAccessException("Error al consultar paquetes", new SQLException("down"));
        when(paqueteDAO.findAllActivos()).thenThrow(falla);

        DataAccessException lanzada = assertThrows(DataAccessException.class, () -> catalogoService.listarPaquetes());

        assertSame(falla, lanzada);
    }

    @Test
    @DisplayName("Una falla de base de datos al cargar la carta se propaga tal cual")
    void shouldPropagateDataAccessFailureWhenLoadingDishes() {
        DataAccessException falla = new DataAccessException("Error al listar platos", new SQLException("down"));
        when(platoDAO.findAllActivos()).thenThrow(falla);
        when(platoDAO.findByCategoria("cena")).thenThrow(falla);

        assertSame(falla, assertThrows(DataAccessException.class, () -> catalogoService.listarPlatos()));
        assertSame(falla, assertThrows(DataAccessException.class, () -> catalogoService.listarPlatosPorCategoria("cena")));
    }

    @Test
    @DisplayName("Una falla de base de datos al cargar servicios adicionales se propaga tal cual")
    void shouldPropagateDataAccessFailureWhenLoadingServices() {
        DataAccessException falla = new DataAccessException("Error al listar servicios", new SQLException("down"));
        when(servicioDAO.findAllActivos()).thenThrow(falla);

        assertSame(falla, assertThrows(DataAccessException.class, () -> catalogoService.listarServiciosAdicionales()));
    }
}
