/*
 * Ventanas modales y mensajes flotantes para acciones ajax de JSF (f:ajax).
 *
 * Los botones declaran lo que quieren con atributos, sin JavaScript en la página:
 *   pt:data-modal-abrir="idModal"   abre el modal cuando la acción ajax termina sin errores
 *   pt:data-modal-cerrar="idModal"  cierra el modal cuando la acción ajax termina sin errores
 * "Sin errores" significa que el bloque de mensajes (mensajes.xhtml) no trae ninguno de
 * severidad error; por eso las acciones deben incluir ":mensajes" en su render. Tampoco se
 * abre ni se cierra nada cuando la respuesta trae el aviso "Algo salió mal".
 */
(function () {
    'use strict';

    var DURACION_AVISO_MS = 6000;
    var faces = window.faces || window.jsf;

    function instancia(idModal) {
        var elemento = document.getElementById(idModal);
        if (!elemento || !window.bootstrap) {
            return null;
        }
        return bootstrap.Modal.getOrCreateInstance(elemento);
    }

    function abrir(idModal) {
        var modal = instancia(idModal);
        if (modal) {
            modal.show();
        }
    }

    function cerrar(idModal) {
        var modal = instancia(idModal);
        if (!modal) {
            return;
        }
        // Evita que el foco quede dentro de un elemento que pasa a estar oculto
        if (document.activeElement && document.activeElement.blur) {
            document.activeElement.blur();
        }
        modal.hide();
    }

    function hayErrores() {
        return document.querySelector('.app-mensajes [data-error="true"]') !== null;
    }

    /**
     * La respuesta redibujó el aviso "Algo salió mal" (ver ErrorSistema): la acción no se completó,
     * así que el modal queda como estaba y el usuario no pierde lo que escribió.
     */
    function fallaDeSistema(datos) {
        var respuesta = datos.responseXML;
        return !!(respuesta && respuesta.querySelector && respuesta.querySelector('update[id="avisoErrorSistema"]'));
    }

    /** Los avisos de éxito o advertencia se retiran solos; los errores esperan a que el usuario los cierre. */
    function programarCierreDeAvisos() {
        var avisos = document.querySelectorAll('.app-mensajes .alert:not([data-error="true"]):not([data-programado])');
        Array.prototype.forEach.call(avisos, function (aviso) {
            aviso.setAttribute('data-programado', 'true');
            window.setTimeout(function () {
                if (!aviso.isConnected) {
                    return;
                }
                if (window.bootstrap) {
                    bootstrap.Alert.getOrCreateInstance(aviso).close();
                } else {
                    aviso.remove();
                }
            }, DURACION_AVISO_MS);
        });
    }

    function avisarFallaDeComunicacion() {
        var contenedor = document.querySelector('.app-mensajes');
        if (!contenedor) {
            return;
        }
        var aviso = document.createElement('div');
        aviso.className = 'alert alert-danger shadow mb-2';
        aviso.setAttribute('role', 'alert');
        aviso.setAttribute('data-error', 'true');
        aviso.textContent = 'No se pudo completar la operación. Recargue la página e inténtelo nuevamente.';
        contenedor.appendChild(aviso);
    }

    if (faces && faces.ajax) {
        faces.ajax.addOnEvent(function (datos) {
            if (datos.status !== 'success') {
                return;
            }
            var origen = datos.source;
            if (origen && origen.getAttribute && !hayErrores() && !fallaDeSistema(datos)) {
                var idAbrir = origen.getAttribute('data-modal-abrir');
                var idCerrar = origen.getAttribute('data-modal-cerrar');
                if (idCerrar) {
                    cerrar(idCerrar);
                }
                if (idAbrir) {
                    abrir(idAbrir);
                }
            }
            programarCierreDeAvisos();
        });

        faces.ajax.addOnError(function (datos) {
            // Una sesión vencida responde con la página de inicio de sesión en lugar de XML:
            // al recargar, el filtro de seguridad lleva al usuario a donde corresponde.
            if (datos.status === 'malformedXML' || datos.status === 'emptyResponse' || datos.status === 'httpError') {
                window.location.reload();
                return;
            }
            avisarFallaDeComunicacion();
        });
    }

    // Al mostrarse un modal el foco pasa a su primer campo editable
    document.addEventListener('shown.bs.modal', function (evento) {
        var campo = evento.target.querySelector(
            'input:not([type="hidden"]):not([type="submit"]):not([type="button"]):not([type="checkbox"]):not([readonly]), select, textarea');
        if (campo) {
            campo.focus();
            if (campo.select) {
                campo.select();
            }
        }
    });

    // Si se cierra un modal mientras otro sigue abierto, la página no debe recuperar el desplazamiento
    document.addEventListener('hidden.bs.modal', function () {
        if (document.querySelector('.modal.show')) {
            document.body.classList.add('modal-open');
        }
    });

    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', programarCierreDeAvisos);
    } else {
        programarCierreDeAvisos();
    }
})();
