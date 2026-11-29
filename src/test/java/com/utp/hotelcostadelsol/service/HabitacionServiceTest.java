package com.utp.hotelcostadelsol.service;

import com.utp.hotelcostadelsol.dao.IAuditoriaDAO;
import com.utp.hotelcostadelsol.dao.IBloqueoHabitacionDAO;
import com.utp.hotelcostadelsol.dao.IHabitacionDAO;
import com.utp.hotelcostadelsol.dao.IReservaDAO;
import com.utp.hotelcostadelsol.dao.ITipoHabitacionDAO;
import com.utp.hotelcostadelsol.model.dto.BloqueoHabitacionDTO;
import com.utp.hotelcostadelsol.model.dto.HabitacionDTO;
import com.utp.hotelcostadelsol.model.dto.TipoHabitacionDTO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * Pruebas unitarias TDD para HabitacionService (cache Guava, edicion, baja logica,
 * gestion de tipos de habitacion y bloqueos sin solapamiento).
 */
@ExtendWith(MockitoExtension.class)
class HabitacionServiceTest {

    @Mock
    private IHabitacionDAO habitacionDAO;

    @Mock
    private ITipoHabitacionDAO tipoHabitacionDAO;

    @Mock
    private IBloqueoHabitacionDAO bloqueoHabitacionDAO;

    @Mock
    private IReservaDAO reservaDAO;

    @Mock
    private IAuditoriaDAO auditoriaDAO;

    private HabitacionService habitacionService;

    @BeforeEach
    void setUp() {
        habitacionService = new HabitacionService(
                habitacionDAO, tipoHabitacionDAO, bloqueoHabitacionDAO, reservaDAO, auditoriaDAO
        );
    }

    @Test
    @DisplayName("Debe almacenar en cache de Google Guava el catalogo de tipos de habitacion")
    void shouldCacheRoomTypesWithGuava() {
        List<TipoHabitacionDTO> tipos = List.of(
                new TipoHabitacionDTO(1, "simple", "Simple", "Desc", new BigDecimal("120.00"), 1)
        );
        when(tipoHabitacionDAO.findAll()).thenReturn(tipos);

        List<TipoHabitacionDTO> firstCall = habitacionService.listarTipos();
        List<TipoHabitacionDTO> secondCall = habitacionService.listarTipos();

        assertEquals(1, firstCall.size());
        assertEquals(1, secondCall.size());
        verify(tipoHabitacionDAO, times(1)).findAll();
    }

    @Test
    @DisplayName("Debe filtrar solo las habitaciones activas con estado DISPONIBLE")
    void shouldFilterAvailableRooms() {
        HabitacionDTO h101 = new HabitacionDTO(1, 1, "101", 1, "Simple", "DISPONIBLE", new BigDecimal("120.00"), "");
        HabitacionDTO h102 = new HabitacionDTO(2, 1, "102", 1, "Simple", "OCUPADA", new BigDecimal("120.00"), "");
        HabitacionDTO h103 = new HabitacionDTO(3, 1, "103", 1, "Simple", "DISPONIBLE", new BigDecimal("120.00"), "");
        h103.setActivo(false);

        when(habitacionDAO.findAll()).thenReturn(List.of(h101, h102, h103));

        List<HabitacionDTO> disponibles = habitacionService.listarDisponibles();

        assertEquals(1, disponibles.size());
        assertEquals("101", disponibles.get(0).getNumero());
    }

    @Test
    @DisplayName("Debe rechazar edicion con numero de habitacion duplicado")
    void shouldRejectEditWithDuplicateRoomNumber() {
        HabitacionDTO h = new HabitacionDTO(1, 1, "102", 1, "Simple", "DISPONIBLE", new BigDecimal("130.00"), "");
        when(habitacionDAO.existsByNumero("102", 1)).thenReturn(true);

        assertThrows(IllegalArgumentException.class, () -> habitacionService.actualizarHabitacion(h, 1));
        verify(habitacionDAO, never()).update(any());
    }

    @Test
    @DisplayName("Debe impedir desactivar habitacion OCUPADA")
    void shouldRejectDeactivatingOccupiedRoom() {
        HabitacionDTO ocupada = new HabitacionDTO(2, 1, "102", 1, "Simple", "OCUPADA", new BigDecimal("120.00"), "");
        when(habitacionDAO.findById(2)).thenReturn(Optional.of(ocupada));

        assertThrows(IllegalStateException.class, () -> habitacionService.cambiarActivoHabitacion(2, false, 1));
        verify(habitacionDAO, never()).updateActivo(anyInt(), anyBoolean());
    }

    @Test
    @DisplayName("Debe invalidar cache Guava al guardar o actualizar un tipo de habitacion")
    void shouldInvalidateCacheWhenSavingRoomType() {
        when(tipoHabitacionDAO.findAll()).thenReturn(List.of(
                new TipoHabitacionDTO(1, "simple", "Simple", "Desc", new BigDecimal("120.00"), 1)
        ));
        habitacionService.listarTipos();

        TipoHabitacionDTO nuevo = new TipoHabitacionDTO(0, "vip", "Suite VIP", "Desc", new BigDecimal("700.00"), 4);
        when(tipoHabitacionDAO.existsByCodigo("vip", null)).thenReturn(false);
        when(tipoHabitacionDAO.save(any())).thenAnswer(inv -> {
            TipoHabitacionDTO t = inv.getArgument(0);
            t.setIdTipo(6);
            return t;
        });

        habitacionService.guardarTipoHabitacion(nuevo, 1);
        habitacionService.listarTipos();

        verify(tipoHabitacionDAO, times(2)).findAll();
    }

    @Test
    @DisplayName("Debe rechazar bloqueo si existe reserva vigente en el intervalo")
    void shouldRejectBlockOverlappingActiveReservation() {
        HabitacionDTO hab = new HabitacionDTO(3, 2, "201", 2, "Deluxe", "DISPONIBLE", new BigDecimal("180.00"), "");
        when(habitacionDAO.findById(3)).thenReturn(Optional.of(hab));
        when(reservaDAO.existeSolapamientoHabitacion(eq(3), any(), any(), isNull())).thenReturn(true);

        assertThrows(IllegalStateException.class, () -> habitacionService.programarBloqueo(
                3, LocalDate.now().plusDays(1), LocalDate.now().plusDays(3), "Pintura", 1
        ));
        verify(bloqueoHabitacionDAO, never()).save(any());

        when(reservaDAO.existeSolapamientoHabitacion(eq(3), any(), any(), isNull())).thenReturn(false);
        when(bloqueoHabitacionDAO.save(any())).thenAnswer(inv -> inv.getArgument(0));
        BloqueoHabitacionDTO creado = habitacionService.programarBloqueo(
                3, LocalDate.now().plusDays(5), LocalDate.now().plusDays(7), "Mantenimiento", 1
        );
        assertEquals("201", creado.getNumeroHabitacion());
    }
}
