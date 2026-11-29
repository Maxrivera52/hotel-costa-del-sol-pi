package com.utp.hotelcostadelsol.config;

import com.utp.hotelcostadelsol.dao.DataAccessException;
import jakarta.faces.FacesException;
import jakarta.faces.context.ExceptionHandler;
import jakarta.faces.context.ExceptionHandlerFactory;
import jakarta.faces.context.ExternalContext;
import jakarta.faces.context.FacesContext;
import jakarta.faces.event.ExceptionQueuedEvent;
import jakarta.faces.event.ExceptionQueuedEventContext;
import jakarta.faces.event.PhaseId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Red de seguridad: una falla de base de datos que ningun bean atrapo lleva a la pagina de error
 * (que abre la ventana modal) en lugar de la traza por defecto del contenedor.
 */
@ExtendWith(MockitoExtension.class)
class DataAccessExceptionHandlerTest {

    @Mock
    private ExceptionHandler wrappedHandler;

    @Mock
    private FacesContext facesContext;

    @Mock
    private ExternalContext externalContext;

    private static DataAccessException fallaDeDatos() {
        return new DataAccessException("Error al listar habitaciones", new SQLException("Connection refused"));
    }

    @Test
    @DisplayName("Una falla de datos mientras se dibuja la pagina redirige a la pagina de error")
    void shouldRedirectToErrorPageWhenFailureHappensWhileRendering() throws Exception {
        List<ExceptionQueuedEvent> events = new ArrayList<>();
        events.add(mockQueuedEvent(new FacesException(new IllegalStateException(fallaDeDatos()))));
        when(wrappedHandler.getUnhandledExceptionQueuedEvents()).thenReturn(events);
        when(facesContext.getResponseComplete()).thenReturn(false);
        when(facesContext.getCurrentPhaseId()).thenReturn(PhaseId.RENDER_RESPONSE);
        when(facesContext.getExternalContext()).thenReturn(externalContext);
        when(externalContext.isResponseCommitted()).thenReturn(false);
        when(externalContext.getRequestContextPath()).thenReturn("/app");

        new DataAccessExceptionHandler(wrappedHandler, () -> facesContext).handle();

        assertTrue(events.isEmpty());
        verify(externalContext).redirect("/app/error.xhtml");
        verify(facesContext).responseComplete();
        verify(wrappedHandler).handle();
    }

    @Test
    @DisplayName("Una falla de datos en una accion deja al usuario en su pagina y abre la ventana modal")
    void shouldKeepCurrentPageAndFlagModalWhenActionFails() throws Exception {
        List<ExceptionQueuedEvent> events = new ArrayList<>();
        events.add(mockQueuedEvent(new FacesException(fallaDeDatos())));
        Map<String, Object> requestMap = new HashMap<>();
        when(wrappedHandler.getUnhandledExceptionQueuedEvents()).thenReturn(events);
        when(facesContext.getResponseComplete()).thenReturn(false);
        when(facesContext.getCurrentPhaseId()).thenReturn(PhaseId.INVOKE_APPLICATION);
        when(facesContext.getExternalContext()).thenReturn(externalContext);
        when(externalContext.getRequestMap()).thenReturn(requestMap);

        new DataAccessExceptionHandler(wrappedHandler, () -> facesContext).handle();

        assertTrue(events.isEmpty());
        assertEquals(Boolean.TRUE, requestMap.get(ErrorSistema.ATRIBUTO_PETICION));
        verify(externalContext, never()).redirect(anyString());
        verify(facesContext, never()).responseComplete();
        verify(wrappedHandler).handle();
    }

    @Test
    @DisplayName("Si la respuesta ya se empezo a enviar no se intenta redirigir")
    void shouldNotRedirectWhenResponseAlreadyCommitted() throws Exception {
        List<ExceptionQueuedEvent> events = new ArrayList<>();
        events.add(mockQueuedEvent(fallaDeDatos()));
        when(wrappedHandler.getUnhandledExceptionQueuedEvents()).thenReturn(events);
        when(facesContext.getResponseComplete()).thenReturn(false);
        when(facesContext.getCurrentPhaseId()).thenReturn(PhaseId.RENDER_RESPONSE);
        when(facesContext.getExternalContext()).thenReturn(externalContext);
        when(externalContext.isResponseCommitted()).thenReturn(true);

        new DataAccessExceptionHandler(wrappedHandler, () -> facesContext).handle();

        assertTrue(events.isEmpty());
        verify(externalContext, never()).redirect(anyString());
        verify(wrappedHandler).handle();
    }

    @Test
    @DisplayName("Las excepciones que no son de datos siguen su curso normal")
    void shouldLeaveOtherExceptionsUntouched() throws Exception {
        List<ExceptionQueuedEvent> events = new ArrayList<>();
        events.add(mockQueuedEvent(new IllegalStateException("otro error")));
        when(wrappedHandler.getUnhandledExceptionQueuedEvents()).thenReturn(events);

        new DataAccessExceptionHandler(wrappedHandler, () -> facesContext).handle();

        assertEquals(1, events.size());
        verify(externalContext, never()).redirect(anyString());
        verify(wrappedHandler).handle();
    }

    @Test
    @DisplayName("La fabrica encadena el manejador de fallas de datos sobre el de vistas expiradas")
    void factoryChainsDataFailureHandlerOverViewExpiredHandler() {
        ExceptionHandlerFactory parentFactory = mock(ExceptionHandlerFactory.class);
        when(parentFactory.getExceptionHandler()).thenReturn(wrappedHandler);

        ExceptionHandler result = new ViewExpiredExceptionHandlerFactory(parentFactory).getExceptionHandler();

        assertInstanceOf(DataAccessExceptionHandler.class, result);
        assertInstanceOf(ViewExpiredExceptionHandler.class, ((DataAccessExceptionHandler) result).getWrapped());
    }

    private ExceptionQueuedEvent mockQueuedEvent(Throwable exception) {
        ExceptionQueuedEventContext context = mock(ExceptionQueuedEventContext.class);
        when(context.getException()).thenReturn(exception);
        ExceptionQueuedEvent event = mock(ExceptionQueuedEvent.class);
        when(event.getContext()).thenReturn(context);
        return event;
    }
}
