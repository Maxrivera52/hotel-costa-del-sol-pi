package com.utp.hotelcostadelsol.config;

import jakarta.faces.component.EditableValueHolder;
import jakarta.faces.component.UIComponent;
import jakarta.faces.component.UIViewRoot;
import jakarta.faces.context.FacesContext;
import jakarta.faces.context.PartialViewContext;
import jakarta.faces.event.PhaseEvent;
import jakarta.faces.event.PhaseId;
import jakarta.faces.event.PhaseListener;

import java.util.Iterator;

/**
 * Hace efectivo {@code <f:ajax resetValues="true">} cuando lo que se redibuja es un formulario completo.
 * <p>
 * Un campo que paso la validacion en un envio rechazado (porque otro campo fallo) conserva el valor
 * escrito y lo sigue mostrando aunque el bean ya tenga otro registro cargado. La version de Mojarra del
 * proyecto solo limpia los campos nombrados uno a uno en {@code render}; este listener limpia tambien
 * los que estan dentro de cada componente redibujado, de modo que un formulario reutilizado en una
 * ventana modal siempre muestra los datos del registro recien seleccionado.
 * <p>
 * No recorre las filas de componentes iterativos (h:dataTable, ui:repeat).
 */
public class ReinicioEntradasAjaxListener implements PhaseListener {

    private static final long serialVersionUID = 1L;

    @Override
    public PhaseId getPhaseId() {
        return PhaseId.RENDER_RESPONSE;
    }

    @Override
    public void beforePhase(PhaseEvent event) {
        FacesContext fc = event.getFacesContext();
        UIViewRoot vista = fc.getViewRoot();
        PartialViewContext parcial = fc.getPartialViewContext();
        if (vista == null || parcial == null || !parcial.isAjaxRequest() || !parcial.isResetValues()) {
            return;
        }
        for (String idCliente : parcial.getRenderIds()) {
            UIComponent componente = buscar(vista, idCliente);
            if (componente != null) {
                reiniciar(componente);
            }
        }
    }

    @Override
    public void afterPhase(PhaseEvent event) {
        // Sin accion: el reinicio debe ocurrir antes de dibujar la respuesta
    }

    private static UIComponent buscar(UIViewRoot vista, String idCliente) {
        try {
            return vista.findComponent(idCliente);
        } catch (IllegalArgumentException idNoResoluble) {
            // Identificador de una fila de tabla u otro que no corresponde a un componente unico
            return null;
        }
    }

    private static void reiniciar(UIComponent componente) {
        if (componente instanceof EditableValueHolder entrada) {
            entrada.resetValue();
        }
        Iterator<UIComponent> hijos = componente.getFacetsAndChildren();
        while (hijos.hasNext()) {
            reiniciar(hijos.next());
        }
    }
}
