package com.utp.hotelcostadelsol.config;

import jakarta.faces.FacesException;
import jakarta.faces.application.ViewExpiredException;
import jakarta.faces.context.ExceptionHandler;
import jakarta.faces.context.ExceptionHandlerFactory;
import jakarta.faces.context.ExternalContext;
import jakarta.faces.context.FacesContext;
import jakarta.faces.event.ExceptionQueuedEvent;
import jakarta.faces.event.ExceptionQueuedEventContext;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ViewExpiredExceptionHandlerTest {

    @Mock
    private ExceptionHandler wrappedHandler;

    @Mock
    private FacesContext facesContext;

    @Mock
    private ExternalContext externalContext;

    @Test
    void handleDirectViewExpiredExceptionRedirectsToLoginAndCompletesResponse() throws Exception {
        List<ExceptionQueuedEvent> events = new ArrayList<>();
        events.add(mockQueuedEvent(new ViewExpiredException("View /login.xhtml could not be restored.", "/login.xhtml")));

        when(wrappedHandler.getUnhandledExceptionQueuedEvents()).thenReturn(events);
        when(facesContext.getResponseComplete()).thenReturn(false);
        when(facesContext.getExternalContext()).thenReturn(externalContext);
        when(externalContext.getRequestContextPath()).thenReturn("/app");

        ViewExpiredExceptionHandler handler = new ViewExpiredExceptionHandler(wrappedHandler, () -> facesContext);
        handler.handle();

        assertTrue(events.isEmpty());
        verify(externalContext).redirect("/app/login.xhtml?expired=true");
        verify(facesContext).responseComplete();
        verify(wrappedHandler).handle();
    }

    @Test
    void handleWrappedViewExpiredExceptionWithRootContextPathRedirectsToRootLogin() throws Exception {
        List<ExceptionQueuedEvent> events = new ArrayList<>();
        FacesException wrapped = new FacesException(new ViewExpiredException("Expired", "/habitaciones.xhtml"));
        events.add(mockQueuedEvent(wrapped));

        when(wrappedHandler.getUnhandledExceptionQueuedEvents()).thenReturn(events);
        when(facesContext.getResponseComplete()).thenReturn(false);
        when(facesContext.getExternalContext()).thenReturn(externalContext);
        when(externalContext.getRequestContextPath()).thenReturn("");

        ViewExpiredExceptionHandler handler = new ViewExpiredExceptionHandler(wrappedHandler, () -> facesContext);
        handler.handle();

        assertTrue(events.isEmpty());
        verify(externalContext).redirect("/login.xhtml?expired=true");
        verify(facesContext).responseComplete();
        verify(wrappedHandler).handle();
    }

    @Test
    void handleNonViewExpiredExceptionLeavesEventAndDelegates() throws Exception {
        List<ExceptionQueuedEvent> events = new ArrayList<>();
        events.add(mockQueuedEvent(new IllegalStateException("Unexpected error")));

        when(wrappedHandler.getUnhandledExceptionQueuedEvents()).thenReturn(events);

        ViewExpiredExceptionHandler handler = new ViewExpiredExceptionHandler(wrappedHandler, () -> facesContext);
        handler.handle();

        assertEquals(1, events.size());
        verify(externalContext, never()).redirect(anyString());
        verify(facesContext, never()).responseComplete();
        verify(wrappedHandler).handle();
    }

    @Test
    void factoryWrapsParentExceptionHandler() {
        ExceptionHandlerFactory parentFactory = mock(ExceptionHandlerFactory.class);
        when(parentFactory.getExceptionHandler()).thenReturn(wrappedHandler);

        ViewExpiredExceptionHandlerFactory factory = new ViewExpiredExceptionHandlerFactory(parentFactory);
        ExceptionHandler result = factory.getExceptionHandler();

        assertInstanceOf(ViewExpiredExceptionHandler.class, ((DataAccessExceptionHandler) result).getWrapped());
        verify(parentFactory).getExceptionHandler();
    }

    private ExceptionQueuedEvent mockQueuedEvent(Throwable exception) {
        ExceptionQueuedEventContext context = mock(ExceptionQueuedEventContext.class);
        when(context.getException()).thenReturn(exception);
        ExceptionQueuedEvent event = mock(ExceptionQueuedEvent.class);
        when(event.getContext()).thenReturn(context);
        return event;
    }
}
