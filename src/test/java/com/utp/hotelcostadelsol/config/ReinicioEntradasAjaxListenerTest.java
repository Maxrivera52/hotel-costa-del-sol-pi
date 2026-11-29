package com.utp.hotelcostadelsol.config;

import jakarta.faces.component.UIComponent;
import jakarta.faces.component.UIForm;
import jakarta.faces.component.UIInput;
import jakarta.faces.component.UIPanel;
import jakarta.faces.component.UIViewRoot;
import jakarta.faces.context.FacesContext;
import jakarta.faces.context.PartialViewContext;
import jakarta.faces.event.PhaseEvent;
import jakarta.faces.event.PhaseId;
import jakarta.faces.lifecycle.Lifecycle;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Un formulario reutilizado en una ventana modal no debe mostrar valores escritos para otro registro.
 */
class ReinicioEntradasAjaxListenerTest {

    private final FacesContext facesContext = mock(FacesContext.class);
    private final PartialViewContext parcial = mock(PartialViewContext.class);
    private final UIViewRoot vista = mock(UIViewRoot.class);

    private final UIForm formulario = mock(UIForm.class);
    private final UIPanel grupo = mock(UIPanel.class);
    private final UIInput campoDirecto = mock(UIInput.class);
    private final UIInput campoAnidado = mock(UIInput.class);

    private final ReinicioEntradasAjaxListener listener = new ReinicioEntradasAjaxListener();

    @BeforeEach
    void setUp() {
        when(facesContext.getViewRoot()).thenReturn(vista);
        when(facesContext.getPartialViewContext()).thenReturn(parcial);
        when(parcial.getRenderIds()).thenReturn(List.of("formEditarHab", "mensajes"));
        when(vista.findComponent("formEditarHab")).thenReturn(formulario);

        // Cada llamada entrega un iterador nuevo, igual que un componente real
        when(formulario.getFacetsAndChildren()).thenAnswer(inv -> List.<UIComponent>of(campoDirecto, grupo).iterator());
        when(grupo.getFacetsAndChildren()).thenAnswer(inv -> List.<UIComponent>of(campoAnidado).iterator());
        when(campoDirecto.getFacetsAndChildren()).thenAnswer(inv -> List.<UIComponent>of().iterator());
        when(campoAnidado.getFacetsAndChildren()).thenAnswer(inv -> List.<UIComponent>of().iterator());
    }

    private PhaseEvent antesDeDibujar() {
        return new PhaseEvent(facesContext, PhaseId.RENDER_RESPONSE, mock(Lifecycle.class));
    }

    @Test
    @DisplayName("Actua justo antes de dibujar la respuesta")
    void shouldListenToRenderResponse() {
        assertEquals(PhaseId.RENDER_RESPONSE, listener.getPhaseId());
    }

    @Test
    @DisplayName("Con resetValues limpia todos los campos del formulario redibujado, incluso los anidados")
    void shouldResetEveryInputInsideRenderedForm() {
        when(parcial.isAjaxRequest()).thenReturn(true);
        when(parcial.isResetValues()).thenReturn(true);

        listener.beforePhase(antesDeDibujar());

        verify(campoDirecto).resetValue();
        verify(campoAnidado).resetValue();
    }

    @Test
    @DisplayName("Sin resetValues conserva lo que el usuario escribio")
    void shouldKeepInputsWhenResetWasNotRequested() {
        when(parcial.isAjaxRequest()).thenReturn(true);
        when(parcial.isResetValues()).thenReturn(false);

        listener.beforePhase(antesDeDibujar());

        verify(campoDirecto, never()).resetValue();
        verify(campoAnidado, never()).resetValue();
    }

    @Test
    @DisplayName("No interviene en peticiones normales de pagina completa")
    void shouldIgnoreFullPageRequests() {
        when(parcial.isAjaxRequest()).thenReturn(false);

        listener.beforePhase(antesDeDibujar());

        verify(campoDirecto, never()).resetValue();
        verify(vista, never()).findComponent("formEditarHab");
    }

    @Test
    @DisplayName("Un identificador que no corresponde a un componente unico se ignora")
    void shouldSkipUnresolvableRenderIds() {
        when(parcial.isAjaxRequest()).thenReturn(true);
        when(parcial.isResetValues()).thenReturn(true);
        when(parcial.getRenderIds()).thenReturn(List.of("formTabla:tabla:0:boton", "formEditarHab"));
        when(vista.findComponent("formTabla:tabla:0:boton")).thenThrow(new IllegalArgumentException("fila"));

        listener.beforePhase(antesDeDibujar());

        verify(campoDirecto).resetValue();
    }
}
