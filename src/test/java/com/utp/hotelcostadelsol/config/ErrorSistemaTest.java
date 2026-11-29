package com.utp.hotelcostadelsol.config;

import com.google.common.util.concurrent.UncheckedExecutionException;
import com.utp.hotelcostadelsol.dao.DataAccessException;
import jakarta.faces.application.FacesMessage;
import jakarta.faces.context.ExternalContext;
import jakarta.faces.context.FacesContext;
import jakarta.faces.context.PartialViewContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Pruebas del aviso de error del sistema: las fallas de base de datos abren la ventana modal
 * y nunca se muestran al usuario como un mensaje de validacion con detalle tecnico.
 */
class ErrorSistemaTest {

    private final FacesContext facesContext = mock(FacesContext.class);
    private final ExternalContext externalContext = mock(ExternalContext.class);
    private final Map<String, Object> requestMap = new HashMap<>();

    @BeforeEach
    void setUp() {
        when(facesContext.getExternalContext()).thenReturn(externalContext);
        when(externalContext.getRequestMap()).thenReturn(requestMap);
    }

    private static DataAccessException fallaDeDatos() {
        return new DataAccessException("Error al listar reservas desde PostgreSQL",
                new SQLException("relation \"comprobantes\" does not exist"));
    }

    @Test
    @DisplayName("Reconoce una falla de datos aunque llegue envuelta en otra excepcion")
    void shouldRecognizeDataFailureAnywhereInCauseChain() {
        assertTrue(ErrorSistema.esFallaDeDatos(fallaDeDatos()));
        assertTrue(ErrorSistema.esFallaDeDatos(new UncheckedExecutionException(fallaDeDatos())));
        assertTrue(ErrorSistema.esFallaDeDatos(new RuntimeException(new IllegalStateException(fallaDeDatos()))));
    }

    @Test
    @DisplayName("Un error de negocio o la ausencia de error no se tratan como falla de datos")
    void shouldNotTreatBusinessErrorsAsDataFailure() {
        assertFalse(ErrorSistema.esFallaDeDatos(new IllegalStateException("La reserva no tiene saldo pendiente")));
        assertFalse(ErrorSistema.esFallaDeDatos(null));
    }

    @Test
    @DisplayName("Una falla de datos marca la peticion para abrir la ventana modal y no agrega mensajes con detalle tecnico")
    void shouldFlagRequestForModalAndHideTechnicalDetailOnDataFailure() {
        ErrorSistema.notificar(facesContext, "Error en Pago", fallaDeDatos());

        assertEquals(Boolean.TRUE, requestMap.get(ErrorSistema.ATRIBUTO_PETICION));
        verify(facesContext, never()).addMessage(any(), any());
    }

    @Test
    @DisplayName("Una falla de datos en una accion ajax agrega el aviso a lo que se redibuja, una sola vez")
    void shouldRenderModalContainerOnAjaxDataFailure() {
        PartialViewContext parcial = mock(PartialViewContext.class);
        List<String> idsARedibujar = new ArrayList<>(List.of("mensajes"));
        when(facesContext.getPartialViewContext()).thenReturn(parcial);
        when(parcial.isAjaxRequest()).thenReturn(true);
        when(parcial.getRenderIds()).thenReturn(idsARedibujar);

        ErrorSistema.notificar(facesContext, "Error en Pago", fallaDeDatos());
        ErrorSistema.notificar(facesContext, "Error en Pago", fallaDeDatos());

        assertEquals(List.of("mensajes", ErrorSistema.ID_AVISO), idsARedibujar);
    }

    @Test
    @DisplayName("Una falla de datos en una peticion normal no altera lo que se redibuja")
    void shouldNotTouchRenderIdsOnFullRequestDataFailure() {
        PartialViewContext parcial = mock(PartialViewContext.class);
        when(facesContext.getPartialViewContext()).thenReturn(parcial);
        when(parcial.isAjaxRequest()).thenReturn(false);

        ErrorSistema.notificar(facesContext, "Error en Pago", fallaDeDatos());

        verify(parcial, never()).getRenderIds();
        assertEquals(Boolean.TRUE, requestMap.get(ErrorSistema.ATRIBUTO_PETICION));
    }

    @Test
    @DisplayName("Un error de negocio se muestra como mensaje y no abre la ventana modal")
    void shouldShowBusinessErrorAsMessageWithoutModal() {
        ErrorSistema.notificar(facesContext, "Error en Pago",
                new IllegalStateException("El número de operación 'OP-1' ya se encuentra registrado."));

        ArgumentCaptor<FacesMessage> mensaje = ArgumentCaptor.forClass(FacesMessage.class);
        verify(facesContext).addMessage(any(), mensaje.capture());
        assertEquals(FacesMessage.SEVERITY_ERROR, mensaje.getValue().getSeverity());
        assertEquals("Error en Pago", mensaje.getValue().getSummary());
        assertEquals("El número de operación 'OP-1' ya se encuentra registrado.", mensaje.getValue().getDetail());
        assertFalse(requestMap.containsKey(ErrorSistema.ATRIBUTO_PETICION));
    }

    @Test
    @DisplayName("Una carga de datos que falla por la base de datos abre la ventana modal y no interrumpe la vista")
    void shouldFlagModalAndReportFailureWhenLoadingFails() {
        boolean cargado = ErrorSistema.cargar(facesContext, () -> {
            throw fallaDeDatos();
        });

        assertFalse(cargado);
        assertEquals(Boolean.TRUE, requestMap.get(ErrorSistema.ATRIBUTO_PETICION));
    }

    @Test
    @DisplayName("Una carga de datos correcta no abre la ventana modal")
    void shouldNotFlagModalWhenLoadingSucceeds() {
        boolean cargado = ErrorSistema.cargar(facesContext, () -> { });

        assertTrue(cargado);
        assertFalse(requestMap.containsKey(ErrorSistema.ATRIBUTO_PETICION));
    }

    @Test
    @DisplayName("Un error de programacion durante la carga no se oculta tras la ventana modal")
    void shouldRethrowNonDataErrorsWhileLoading() {
        IllegalStateException bug = new IllegalStateException("estado inesperado");

        IllegalStateException lanzada = assertThrows(IllegalStateException.class,
                () -> ErrorSistema.cargar(facesContext, () -> {
                    throw bug;
                }));

        assertSame(bug, lanzada);
        assertFalse(requestMap.containsKey(ErrorSistema.ATRIBUTO_PETICION));
    }
}
