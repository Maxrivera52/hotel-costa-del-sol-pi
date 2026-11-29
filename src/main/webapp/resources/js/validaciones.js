/*
 * Validacion en tiempo real (oninput / keydown / change / submit) y tipado estricto
 * para formularios Facelets (JSF + Bootstrap 5.3).
 *
 * Funciona con delegacion de eventos en document y se re-sincroniza tras respuestas
 * AJAX de JSF (faces.ajax) y apertura/cierre de ventanas modales Bootstrap.
 */
(function () {
    'use strict';

    var faces = window.faces || window.jsf;

    var REGEX_EMAIL = /^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$/;
    var REGEX_TELEFONO = /^[+]?[0-9()\s-]{7,20}$/;
    var REGEX_DNI = /^\d{8}$/;
    var REGEX_CE = /^[A-Za-z0-9]{9,12}$/;
    var REGEX_PASAPORTE = /^[A-Za-z0-9]{6,15}$/;
    var REGEX_RUC = /^\d{11}$/;
    var REGEX_USERNAME = /^[A-Za-z0-9._-]{3,50}$/;
    var REGEX_NOMBRE = /^[A-Za-zÁÉÍÓÚáéíóúÑñÜü'.\s-]{2,150}$/;
    var REGEX_CODIGO_HAB = /^[A-Za-z0-9-]{1,10}$/;
    var REGEX_CODIGO_CAT = /^[a-z0-9_-]{2,30}$/;
    var REGEX_OPERACION = /^[A-Za-z0-9_/-]{3,50}$/;
    var REGEX_LLAVE = /^[A-Za-z0-9_-]{3,30}$/;
    var REGEX_ENTERO = /^\d+$/;
    var REGEX_DECIMAL = /^\d+(\.\d{1,2})?$/;
    var REGEX_FECHA_ISO = /^\d{4}-\d{2}-\d{2}$/;

    function esTeclaControl(evento) {
        if (evento.ctrlKey || evento.metaKey || evento.altKey) {
            return true;
        }
        var tecla = evento.key;
        return tecla === 'Backspace' || tecla === 'Delete' || tecla === 'Tab'
            || tecla === 'Enter' || tecla === 'Escape' || tecla === 'ArrowLeft'
            || tecla === 'ArrowRight' || tecla === 'ArrowUp' || tecla === 'ArrowDown'
            || tecla === 'Home' || tecla === 'End';
    }

    function contarDigitos(texto) {
        var total = 0;
        for (var i = 0; i < texto.length; i++) {
            var ch = texto.charCodeAt(i);
            if (ch >= 48 && ch <= 57) {
                total++;
            }
        }
        return total;
    }

    function obtenerFeedback(campo) {
        var siguiente = campo.nextElementSibling;
        if (siguiente && siguiente.classList && siguiente.classList.contains('app-val-feedback')) {
            return siguiente;
        }
        return null;
    }

    function aplicarEstadoVisual(campo, mensajeError, esValidoExplicitamente) {
        if (!campo) {
            return;
        }
        campo.setCustomValidity(mensajeError || '');

        var feedback = obtenerFeedback(campo);
        if (mensajeError) {
            campo.classList.remove('is-valid');
            campo.classList.add('is-invalid');
            if (!feedback) {
                feedback = document.createElement('div');
                feedback.className = 'invalid-feedback app-val-feedback';
                campo.insertAdjacentElement('afterend', feedback);
            }
            feedback.textContent = mensajeError;
        } else {
            campo.classList.remove('is-invalid');
            if (feedback) {
                feedback.textContent = '';
            }
            var tieneValor = (campo.value || '').trim().length > 0;
            if (esValidoExplicitamente && tieneValor) {
                campo.classList.add('is-valid');
            } else {
                campo.classList.remove('is-valid');
            }
        }
    }

    function limpiarEstadoVisual(contenedor) {
        if (!contenedor) {
            return;
        }
        var campos = contenedor.querySelectorAll('input, select, textarea');
        Array.prototype.forEach.call(campos, function (campo) {
            campo.classList.remove('is-invalid', 'is-valid');
            if (typeof campo.setCustomValidity === 'function') {
                campo.setCustomValidity('');
            }
        });
        var mensajes = contenedor.querySelectorAll('.app-val-feedback');
        Array.prototype.forEach.call(mensajes, function (msg) {
            msg.remove();
        });
    }

    function obtenerTipoDocumentoPara(campoDoc) {
        var grupo = campoDoc.getAttribute('data-doc-grupo');
        if (!grupo) {
            return 'DNI';
        }
        var ambito = campoDoc.form || document;
        var selectTipo = ambito.querySelector('select[data-doc-tipo="' + grupo + '"]');
        return selectTipo && selectTipo.value ? selectTipo.value.toUpperCase() : 'DNI';
    }

    function configurarAtributosDocumento(campoDoc, tipo) {
        if (tipo === 'CE') {
            campoDoc.setAttribute('inputmode', 'text');
            campoDoc.setAttribute('maxlength', '12');
            campoDoc.setAttribute('pattern', '[A-Za-z0-9]{9,12}');
            campoDoc.setAttribute('placeholder', '9 a 12 caracteres');
        } else if (tipo === 'PASAPORTE') {
            campoDoc.setAttribute('inputmode', 'text');
            campoDoc.setAttribute('maxlength', '15');
            campoDoc.setAttribute('pattern', '[A-Za-z0-9]{6,15}');
            campoDoc.setAttribute('placeholder', '6 a 15 caracteres');
        } else {
            campoDoc.setAttribute('inputmode', 'numeric');
            campoDoc.setAttribute('maxlength', '8');
            campoDoc.setAttribute('pattern', '[0-9]{8}');
            campoDoc.setAttribute('placeholder', '8 dígitos');
        }
    }

    function sanearValorDocumento(campoDoc, tipo) {
        var valor = campoDoc.value || '';
        if (tipo === 'CE') {
            valor = valor.replace(/[^A-Za-z0-9]/g, '').toUpperCase().slice(0, 12);
        } else if (tipo === 'PASAPORTE') {
            valor = valor.replace(/[^A-Za-z0-9]/g, '').toUpperCase().slice(0, 15);
        } else {
            valor = valor.replace(/\D/g, '').slice(0, 8);
        }
        if (campoDoc.value !== valor) {
            campoDoc.value = valor;
        }
    }

    function sanearCampoEnInput(campo) {
        var regla = campo.getAttribute('data-validar');
        if (!regla) {
            return;
        }
        var original = campo.value || '';
        var limpio = original;

        switch (regla) {
            case 'email':
            case 'identificador':
                limpio = original.replace(/\s+/g, '');
                break;
            case 'telefono':
                limpio = original.replace(/[^0-9+\-\s()]/g, '');
                break;
            case 'ruc':
                limpio = original.replace(/\D/g, '').slice(0, 11);
                break;
            case 'documento':
                sanearValorDocumento(campo, obtenerTipoDocumentoPara(campo));
                return;
            case 'username':
                limpio = original.replace(/[^A-Za-z0-9._-]/g, '').slice(0, 50);
                break;
            case 'nombre':
                limpio = original.replace(/[^A-Za-zÁÉÍÓÚáéíóúÑñÜü'.\s-]/g, '').replace(/^\s+/, '');
                break;
            case 'codigo-hab':
                limpio = original.replace(/[^A-Za-z0-9-]/g, '').toUpperCase().slice(0, 10);
                break;
            case 'codigo-cat':
                limpio = original.replace(/[^a-zA-Z0-9_-]/g, '').toLowerCase().slice(0, 30);
                break;
            case 'operacion':
                limpio = original.replace(/[^A-Za-z0-9_/-]/g, '').toUpperCase().slice(0, 50);
                break;
            case 'llave':
                limpio = original.replace(/[^A-Za-z0-9_-]/g, '').toUpperCase().slice(0, 30);
                break;
            default:
                return;
        }

        if (original !== limpio) {
            campo.value = limpio;
        }
    }

    function validarNumeroEntero(campo) {
        if (campo.validity && campo.validity.badInput) {
            return 'Ingrese un número entero válido.';
        }
        var valor = (campo.value || '').trim();
        if (!valor) {
            if (campo.required) {
                return campo.getAttribute('data-msg-requerido') || 'Este campo numérico es obligatorio.';
            }
            return '';
        }
        if (!REGEX_ENTERO.test(valor)) {
            return 'Ingrese solo números enteros (sin decimales ni letras).';
        }
        var num = parseInt(valor, 10);
        var minAttr = campo.getAttribute('min');
        var maxAttr = campo.getAttribute('max');
        if (minAttr !== null && minAttr !== '' && num < parseInt(minAttr, 10)) {
            return 'El valor mínimo permitido es ' + minAttr + '.';
        }
        if (maxAttr !== null && maxAttr !== '' && num > parseInt(maxAttr, 10)) {
            return 'El valor máximo permitido es ' + maxAttr + '.';
        }
        return '';
    }

    function validarNumeroDecimal(campo) {
        if (campo.validity && campo.validity.badInput) {
            return 'Ingrese un monto numérico válido.';
        }
        var valor = (campo.value || '').trim();
        if (!valor) {
            if (campo.required) {
                return campo.getAttribute('data-msg-requerido') || 'Este monto es obligatorio.';
            }
            return '';
        }
        if (!REGEX_DECIMAL.test(valor)) {
            return 'Ingrese un monto válido (máximo 2 decimales).';
        }
        var num = parseFloat(valor);
        var minAttr = campo.getAttribute('min');
        var maxAttr = campo.getAttribute('max');
        if (minAttr !== null && minAttr !== '' && num < parseFloat(minAttr)) {
            return 'El monto mínimo permitido es ' + minAttr + '.';
        }
        if (maxAttr !== null && maxAttr !== '' && num > parseFloat(maxAttr)) {
            return 'El monto máximo permitido es ' + maxAttr + '.';
        }
        return '';
    }

    function validarGrupoPassword(campo) {
        var regla = campo.getAttribute('data-validar');
        var grupo = campo.getAttribute('data-pass-grupo');
        var valor = campo.value || '';

        if (regla === 'password') {
            if (!valor) {
                return campo.required ? 'Debe ingresar una contraseña.' : '';
            }
            if (valor.length < 6) {
                return 'La contraseña debe tener al menos 6 caracteres.';
            }
            return '';
        }

        if (regla === 'password-opcional') {
            if (valor && valor.length < 6) {
                return 'La nueva contraseña debe tener al menos 6 caracteres.';
            }
            return '';
        }

        if (regla === 'password-confirm') {
            var ambito = campo.form || document;
            var principal = ambito.querySelector('[data-pass-grupo="' + grupo + '"][data-validar="password"], [data-pass-grupo="' + grupo + '"][data-validar="password-opcional"]');
            var valorPrincipal = principal ? (principal.value || '') : '';
            if (!valor && !valorPrincipal) {
                return campo.required ? 'Debe confirmar la contraseña.' : '';
            }
            if (valor !== valorPrincipal) {
                return 'Las contraseñas ingresadas no coinciden.';
            }
            return '';
        }

        return '';
    }

    function validarCampo(campo) {
        if (!campo || campo.disabled || campo.readOnly || campo.type === 'hidden') {
            return true;
        }
        var regla = campo.getAttribute('data-validar');
        var valor = (campo.value || '').trim();
        var error = '';

        if (regla === 'entero') {
            error = validarNumeroEntero(campo);
        } else if (regla === 'decimal' || regla === 'decimal-cero') {
            error = validarNumeroDecimal(campo);
        } else if (regla === 'password' || regla === 'password-opcional' || regla === 'password-confirm') {
            error = validarGrupoPassword(campo);
        } else if (!valor) {
            if (campo.required) {
                error = campo.getAttribute('data-msg-requerido') || 'Este campo es obligatorio.';
            }
        } else {
            switch (regla) {
                case 'email':
                    if (!REGEX_EMAIL.test(valor)) {
                        error = 'Ingrese un correo electrónico válido (ej. usuario@dominio.com).';
                    }
                    break;
                case 'telefono':
                    var digitos = contarDigitos(valor);
                    if (!REGEX_TELEFONO.test(valor) || digitos < 7 || digitos > 15) {
                        error = 'Ingrese un teléfono válido (entre 7 y 15 dígitos).';
                    }
                    break;
                case 'ruc':
                    if (!REGEX_RUC.test(valor)) {
                        error = 'El RUC debe tener exactamente 11 dígitos numéricos.';
                    }
                    break;
                case 'documento':
                    var tipoDoc = obtenerTipoDocumentoPara(campo);
                    if (tipoDoc === 'CE' && !REGEX_CE.test(valor)) {
                        error = 'El Carné de Extranjería debe tener entre 9 y 12 caracteres alfanuméricos.';
                    } else if (tipoDoc === 'PASAPORTE' && !REGEX_PASAPORTE.test(valor)) {
                        error = 'El Pasaporte debe tener entre 6 y 15 caracteres alfanuméricos.';
                    } else if (tipoDoc === 'DNI' && !REGEX_DNI.test(valor)) {
                        error = 'El DNI debe tener exactamente 8 dígitos numéricos.';
                    }
                    break;
                case 'username':
                    if (!REGEX_USERNAME.test(valor)) {
                        error = 'De 3 a 50 caracteres: letras, números, punto, guion o guion bajo (sin @ ni espacios).';
                    }
                    break;
                case 'nombre':
                    if (valor.length < 2 || !REGEX_NOMBRE.test(valor)) {
                        error = 'Ingrese un nombre válido (solo letras y espacios, mínimo 2 caracteres).';
                    }
                    break;
                case 'codigo-hab':
                    if (!REGEX_CODIGO_HAB.test(valor)) {
                        error = 'Use entre 1 y 10 caracteres alfanuméricos o guion.';
                    }
                    break;
                case 'codigo-cat':
                    if (!REGEX_CODIGO_CAT.test(valor)) {
                        error = 'Use entre 2 y 30 caracteres (letras, números, guion o guion bajo).';
                    }
                    break;
                case 'operacion':
                    if (!REGEX_OPERACION.test(valor)) {
                        error = 'Ingrese entre 3 y 50 caracteres válidos (letras, números, -, _ o /).';
                    }
                    break;
                case 'llave':
                    if (!REGEX_LLAVE.test(valor)) {
                        error = 'El código de llave debe tener entre 3 y 30 caracteres válidos.';
                    }
                    break;
                default:
                    if (campo.type === 'date' && !REGEX_FECHA_ISO.test(valor)) {
                        error = 'Seleccione una fecha válida.';
                    }
                    break;
            }
        }

        var marcarValido = Boolean(regla) || campo.required || campo.type === 'date';
        aplicarEstadoVisual(campo, error, marcarValido);
        return !error;
    }

    function sumarDiaIsoUtc(fechaIso, dias) {
        if (!REGEX_FECHA_ISO.test(fechaIso)) {
            return '';
        }
        var partes = fechaIso.split('-');
        var ms = Date.UTC(parseInt(partes[0], 10), parseInt(partes[1], 10) - 1, parseInt(partes[2], 10));
        var destino = new Date(ms + dias * 86400000);
        var y = destino.getUTCFullYear();
        var m = String(destino.getUTCMonth() + 1).padStart(2, '0');
        var d = String(destino.getUTCDate()).padStart(2, '0');
        return y + '-' + m + '-' + d;
    }

    function sincronizarParejaFechas(grupo, ambito) {
        var raiz = ambito || document;
        var inicio = raiz.querySelector('[data-fecha-inicio="' + grupo + '"]');
        var fin = raiz.querySelector('[data-fecha-fin="' + grupo + '"]');
        if (!inicio || !fin) {
            return true;
        }
        var estricta = fin.getAttribute('data-fecha-estricta') === 'true';
        var valIni = (inicio.value || '').trim();
        var valFin = (fin.value || '').trim();

        if (valIni && REGEX_FECHA_ISO.test(valIni)) {
            var minFin = estricta ? sumarDiaIsoUtc(valIni, 1) : valIni;
            if (minFin) {
                fin.setAttribute('min', minFin);
            }
        } else {
            fin.removeAttribute('min');
        }

        validarCampo(inicio);

        if (valIni && valFin && REGEX_FECHA_ISO.test(valIni) && REGEX_FECHA_ISO.test(valFin)) {
            var invalida = estricta ? (valFin <= valIni) : (valFin < valIni);
            if (invalida) {
                var msg = estricta
                    ? 'La fecha de salida debe ser posterior a la fecha de inicio.'
                    : 'La fecha final no puede ser anterior a la fecha inicial.';
                aplicarEstadoVisual(fin, msg, true);
                return false;
            }
        }
        return validarCampo(fin);
    }

    function sincronizarDocumentos(ambito, sanearValor) {
        var raiz = ambito || document;
        var camposDoc = raiz.querySelectorAll('[data-validar="documento"]');
        Array.prototype.forEach.call(camposDoc, function (campoDoc) {
            var tipo = obtenerTipoDocumentoPara(campoDoc);
            configurarAtributosDocumento(campoDoc, tipo);
            if (sanearValor) {
                sanearValorDocumento(campoDoc, tipo);
                validarCampo(campoDoc);
            }
        });
    }

    function sincronizarComprobanteFactura(ambito) {
        var raiz = ambito || document;
        var selectores = raiz.querySelectorAll('[data-comprobante-selector]');
        Array.prototype.forEach.call(selectores, function (selector) {
            var grupo = selector.getAttribute('data-comprobante-selector');
            var esFactura = (selector.value || '').toUpperCase() === 'FACTURA';
            var form = selector.form || raiz;
            var campos = form.querySelectorAll('[data-factura-campo="' + grupo + '"]');
            Array.prototype.forEach.call(campos, function (campo) {
                campo.required = esFactura;
                if (!esFactura) {
                    aplicarEstadoVisual(campo, '', false);
                } else if ((campo.value || '').trim().length > 0) {
                    validarCampo(campo);
                }
            });
        });
    }

    function sincronizarTodasFechas(ambito) {
        var raiz = ambito || document;
        var inicios = raiz.querySelectorAll('[data-fecha-inicio]');
        Array.prototype.forEach.call(inicios, function (inicio) {
            var grupo = inicio.getAttribute('data-fecha-inicio');
            var form = inicio.form || raiz;
            var fin = form.querySelector('[data-fecha-fin="' + grupo + '"]');
            if (fin && (inicio.value || '').trim() && REGEX_FECHA_ISO.test(inicio.value.trim())) {
                var estricta = fin.getAttribute('data-fecha-estricta') === 'true';
                var minFin = estricta ? sumarDiaIsoUtc(inicio.value.trim(), 1) : inicio.value.trim();
                if (minFin) {
                    fin.setAttribute('min', minFin);
                }
            }
        });
    }

    function sincronizarTodo(ambito) {
        sincronizarDocumentos(ambito, false);
        sincronizarComprobanteFactura(ambito);
        sincronizarTodasFechas(ambito);
    }

    function validarFormularioCompleto(form) {
        if (!form) {
            return true;
        }
        sincronizarComprobanteFactura(form);
        var todoValido = true;

        var campos = form.querySelectorAll('input, select, textarea');
        Array.prototype.forEach.call(campos, function (campo) {
            if (!validarCampo(campo)) {
                todoValido = false;
            }
        });

        var inicios = form.querySelectorAll('[data-fecha-inicio]');
        Array.prototype.forEach.call(inicios, function (inicio) {
            var grupo = inicio.getAttribute('data-fecha-inicio');
            if (!sincronizarParejaFechas(grupo, form)) {
                todoValido = false;
            }
        });

        return todoValido && form.checkValidity();
    }

    // Bloqueo de teclas no numericas en campos type="number" (e, E, +, -, etc.)
    document.addEventListener('keydown', function (evento) {
        var campo = evento.target;
        if (!campo || campo.tagName !== 'INPUT') {
            return;
        }
        var regla = campo.getAttribute('data-validar');
        if (regla !== 'entero' && regla !== 'decimal' && regla !== 'decimal-cero') {
            return;
        }
        if (esTeclaControl(evento)) {
            return;
        }
        var key = evento.key;
        if (/^[0-9]$/.test(key)) {
            return;
        }
        if ((regla === 'decimal' || regla === 'decimal-cero') && key === '.') {
            if ((campo.value || '').indexOf('.') === -1) {
                return;
            }
        }
        evento.preventDefault();
    });

    // Saneamiento al pegar en campos numericos
    document.addEventListener('paste', function (evento) {
        var campo = evento.target;
        if (!campo || campo.tagName !== 'INPUT') {
            return;
        }
        var regla = campo.getAttribute('data-validar');
        if (regla !== 'entero' && regla !== 'decimal' && regla !== 'decimal-cero') {
            return;
        }
        var clipboard = evento.clipboardData || window.clipboardData;
        if (!clipboard) {
            return;
        }
        var texto = clipboard.getData('text') || '';
        var limpio;
        if (regla === 'entero') {
            limpio = texto.replace(/\D/g, '');
        } else {
            limpio = texto.replace(/,/g, '.').replace(/[^0-9.]/g, '');
            var primerPunto = limpio.indexOf('.');
            if (primerPunto !== -1) {
                var enteroParte = limpio.slice(0, primerPunto + 1);
                var decParte = limpio.slice(primerPunto + 1).replace(/\./g, '').slice(0, 2);
                limpio = enteroParte + decParte;
            }
        }
        if (limpio !== texto) {
            evento.preventDefault();
            campo.value = limpio;
            validarCampo(campo);
        }
    });

    // Saneamiento y validacion instantanea mientras el usuario escribe
    document.addEventListener('input', function (evento) {
        var campo = evento.target;
        if (!campo || (campo.tagName !== 'INPUT' && campo.tagName !== 'TEXTAREA')) {
            return;
        }
        sanearCampoEnInput(campo);
        validarCampo(campo);

        var passGrupo = campo.getAttribute('data-pass-grupo');
        if (passGrupo && campo.getAttribute('data-validar') !== 'password-confirm') {
            var ambito = campo.form || document;
            var confirm = ambito.querySelector('[data-pass-grupo="' + passGrupo + '"][data-validar="password-confirm"]');
            if (confirm && (confirm.value || '').length > 0) {
                validarCampo(confirm);
            }
        }
    });

    document.addEventListener('change', function (evento) {
        var campo = evento.target;
        if (!campo) {
            return;
        }
        if (campo.matches && campo.matches('select[data-doc-tipo]')) {
            var grupoDoc = campo.getAttribute('data-doc-tipo');
            var ambitoDoc = campo.form || document;
            var inputDoc = ambitoDoc.querySelector('[data-doc-grupo="' + grupoDoc + '"]');
            if (inputDoc) {
                var tipo = obtenerTipoDocumentoPara(inputDoc);
                configurarAtributosDocumento(inputDoc, tipo);
                sanearValorDocumento(inputDoc, tipo);
                validarCampo(inputDoc);
            }
            return;
        }

        if (campo.matches && campo.matches('select[data-comprobante-selector]')) {
            sincronizarComprobanteFactura(campo.form || document);
            return;
        }

        var grupoFecha = campo.getAttribute('data-fecha-inicio') || campo.getAttribute('data-fecha-fin');
        if (grupoFecha) {
            sincronizarParejaFechas(grupoFecha, campo.form || document);
            return;
        }

        if (campo.getAttribute('data-validar') || campo.required) {
            validarCampo(campo);
        }
    });

    // Validacion antes de envio tradicional
    document.addEventListener('submit', function (evento) {
        var form = evento.target;
        if (!form || form.tagName !== 'FORM') {
            return;
        }
        var submitter = evento.submitter;
        if (submitter && (submitter.hasAttribute('formnovalidate') || submitter.formNoValidate)) {
            return;
        }
        if (!validarFormularioCompleto(form)) {
            evento.preventDefault();
            form.reportValidity();
        }
    }, true);

    // Validacion antes de envio AJAX JSF en botones marcados con pt:data-validar-form="true"
    document.addEventListener('click', function (evento) {
        var btn = evento.target && evento.target.closest ? evento.target.closest('[data-validar-form="true"]') : null;
        if (!btn) {
            return;
        }
        var form = btn.form || btn.closest('form');
        if (!form) {
            return;
        }
        if (!validarFormularioCompleto(form)) {
            evento.preventDefault();
            evento.stopImmediatePropagation();
            form.reportValidity();
        }
    }, true);

    document.addEventListener('shown.bs.modal', function (evento) {
        sincronizarTodo(evento.target);
    });

    document.addEventListener('hidden.bs.modal', function (evento) {
        limpiarEstadoVisual(evento.target);
    });

    if (faces && faces.ajax) {
        faces.ajax.addOnEvent(function (datos) {
            if (datos.status === 'success') {
                sincronizarTodo(document);
            }
        });
    }

    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', function () {
            sincronizarTodo(document);
        });
    } else {
        sincronizarTodo(document);
    }
})();
