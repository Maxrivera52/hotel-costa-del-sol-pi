package com.utp.hotelcostadelsol.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pruebas unitarias para ValidadorCampos: correo, telefono, documentos y fechas ISO.
 */
class ValidadorCamposTest {

    @Test
    @DisplayName("Debe validar correos electronicos bien formados y rechazar formatos invalidos")
    void shouldValidateEmails() {
        assertTrue(ValidadorCampos.esCorreoValido("usuario@dominio.pe"));
        assertTrue(ValidadorCampos.esCorreoValido("  piero_123aqp@hotmail.com  "));
        assertTrue(ValidadorCampos.esCorreoValido("nombre.apellido+tag@sub.empresa.com"));

        assertFalse(ValidadorCampos.esCorreoValido(null));
        assertFalse(ValidadorCampos.esCorreoValido("   "));
        assertFalse(ValidadorCampos.esCorreoValido("sin-arroba.com"));
        assertFalse(ValidadorCampos.esCorreoValido("con espacio@dominio.com"));
        assertFalse(ValidadorCampos.esCorreoValido("usuario@dominio"));
        assertFalse(ValidadorCampos.esCorreoValido("usuario@dominio.a"));
        assertFalse(ValidadorCampos.esCorreoValido("a@b.c"));
    }

    @Test
    @DisplayName("Debe validar telefonos entre 7 y 15 digitos con simbolos permitidos")
    void shouldValidatePhones() {
        assertTrue(ValidadorCampos.esTelefonoValido("987654321"));
        assertTrue(ValidadorCampos.esTelefonoValido("+51 (74) 227272"));
        assertTrue(ValidadorCampos.esTelefonoValido("+51 957 474 382"));
        assertTrue(ValidadorCampos.esTelefonoValido("2272721"));

        assertFalse(ValidadorCampos.esTelefonoValido(null));
        assertFalse(ValidadorCampos.esTelefonoValido("123456"));
        assertFalse(ValidadorCampos.esTelefonoValido("abc987654"));
        assertFalse(ValidadorCampos.esTelefonoValido("1234567890123456"));
    }

    @Test
    @DisplayName("Debe validar numero de documento segun tipo DNI, CE o PASAPORTE")
    void shouldValidateDocumentByType() {
        assertDoesNotThrow(() -> ValidadorCampos.validarDocumento("DNI", "70112233"));
        assertDoesNotThrow(() -> ValidadorCampos.validarDocumento("CE", "001234567"));
        assertDoesNotThrow(() -> ValidadorCampos.validarDocumento("PASAPORTE", "AB123456"));

        assertThrows(IllegalArgumentException.class, () -> ValidadorCampos.validarDocumento("DNI", "1234567"));
        assertThrows(IllegalArgumentException.class, () -> ValidadorCampos.validarDocumento("DNI", "7011223A"));
        assertThrows(IllegalArgumentException.class, () -> ValidadorCampos.validarDocumento("CE", "12345"));
        assertThrows(IllegalArgumentException.class, () -> ValidadorCampos.validarDocumento("PASAPORTE", "AB-12"));
        assertThrows(IllegalArgumentException.class, () -> ValidadorCampos.validarDocumento("DNI", "   "));
    }

    @Test
    @DisplayName("Debe parsear fechas ISO YYYY-MM-DD obligatorias y opcionales con mensajes claros")
    void shouldParseIsoDates() {
        assertEquals(LocalDate.of(2026, 12, 15),
                ValidadorCampos.parsearFechaIso(" 2026-12-15 ", "fecha de check-in"));
        assertNull(ValidadorCampos.parsearFechaIsoOpcional("   ", "fecha de check-in"));
        assertEquals(LocalDate.of(2026, 12, 18),
                ValidadorCampos.parsearFechaIsoOpcional("2026-12-18", "fecha de check-out"));

        IllegalArgumentException vacia = assertThrows(IllegalArgumentException.class,
                () -> ValidadorCampos.parsearFechaIso("  ", "fecha de check-in"));
        assertTrue(vacia.getMessage().contains("obligatoria"));

        IllegalArgumentException invalida = assertThrows(IllegalArgumentException.class,
                () -> ValidadorCampos.parsearFechaIso("15/12/2026", "fecha de check-in"));
        assertTrue(invalida.getMessage().contains("AAAA-MM-DD"));
    }
}
