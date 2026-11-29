package com.utp.hotelcostadelsol.config;

import com.utp.hotelcostadelsol.service.ValidadorCampos;
import jakarta.faces.component.UIComponent;
import jakarta.faces.component.UIViewRoot;
import jakarta.faces.context.FacesContext;
import jakarta.faces.convert.BigDecimalConverter;
import jakarta.faces.convert.IntegerConverter;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import javax.xml.parsers.DocumentBuilderFactory;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifica que todas las vistas Facelets (.xhtml) sean XML valido, declaren los tipos HTML5
 * esperados (date, number, email, tel, search) con regex compatibles y no rompan los conversores JSF.
 */
class VistaInputsValidacionTest {

    private static final String NS_PASSTHROUGH = "jakarta.faces.passthrough";
    private static final String NS_HTML = "jakarta.faces.html";
    private static final String NS_CORE = "jakarta.faces.core";
    private static final Path WEBAPP_DIR = Path.of("src", "main", "webapp");

    @Test
    @DisplayName("Todas las vistas XHTML deben ser XML valido y sus regex pt:pattern deben compilar")
    void allXhtmlViewsShouldBeValidXmlWithValidRegexPatterns() throws Exception {
        List<Path> vistas;
        try (Stream<Path> walk = Files.walk(WEBAPP_DIR)) {
            vistas = walk.filter(p -> p.toString().endsWith(".xhtml")).toList();
        }
        assertFalse(vistas.isEmpty(), "Debe existir al menos una vista XHTML.");

        for (Path vista : vistas) {
            Document doc = parsearXml(vista);
            NodeList inputs = doc.getElementsByTagNameNS(NS_HTML, "inputText");
            for (int i = 0; i < inputs.getLength(); i++) {
                Element el = (Element) inputs.item(i);
                String pattern = el.getAttributeNS(NS_PASSTHROUGH, "pattern");
                if (!pattern.isEmpty()) {
                    assertDoesNotThrow(() -> Pattern.compile(pattern),
                            "Regex invalido en " + vista.getFileName() + ": " + pattern);
                }
                String tipo = el.getAttributeNS(NS_PASSTHROUGH, "type");
                if ("number".equals(tipo) || "date".equals(tipo)) {
                    assertFalse(tieneHijoConvertidorIncompatible(el),
                            "Input " + tipo + " en " + vista.getFileName() + " no debe usar convertNumber/convertDateTime.");
                }
            }
        }
    }

    @Test
    @DisplayName("layout.xhtml debe incluir validaciones.js")
    void layoutShouldIncludeValidacionesScript() throws Exception {
        String layout = Files.readString(WEBAPP_DIR.resolve("WEB-INF/templates/layout.xhtml"));
        assertTrue(layout.contains("js/validaciones.js"),
                "layout.xhtml debe registrar resources/js/validaciones.js");
    }

    @Test
    @DisplayName("Las vistas con formularios deben declarar tipos explicitos date, number, email, tel y search")
    void formsShouldDeclareExplicitHtml5InputTypes() throws Exception {
        Map<String, Element> contacto = mapearInputsPorId(WEBAPP_DIR.resolve("contacto.xhtml"));
        assertTipo(contacto.get("email"), "email");
        assertTrue(hasPattern(contacto.get("email")));
        assertTipo(contacto.get("telefono"), "tel");
        assertTipo(contacto.get("checkin"), "date");
        assertTipo(contacto.get("checkout"), "date");
        assertTipo(contacto.get("huespedes"), "number");
        assertEquals("1", attrPt(contacto.get("huespedes"), "step"));

        Map<String, Element> registro = mapearInputsPorId(WEBAPP_DIR.resolve("registro.xhtml"));
        assertTipo(registro.get("email"), "email");
        assertTrue(hasPattern(registro.get("email")));
        assertTipo(registro.get("telefono"), "tel");
        assertTipo(registro.get("docNum"), "text");

        Map<String, Element> perfil = mapearInputsPorId(WEBAPP_DIR.resolve("perfil.xhtml"));
        assertTipo(perfil.get("email"), "email");
        assertTrue(hasPattern(perfil.get("email")));
        assertTipo(perfil.get("telefono"), "tel");

        Map<String, Element> habitaciones = mapearInputsPorId(WEBAPP_DIR.resolve("habitaciones.xhtml"));
        assertTipo(habitaciones.get("piso"), "number");
        assertTipo(habitaciones.get("precio"), "number");
        assertEquals("0.01", attrPt(habitaciones.get("precio"), "step"));
        assertTipo(habitaciones.get("tarifa"), "number");
        assertTipo(habitaciones.get("capacidad"), "number");
        assertTipo(habitaciones.get("desde"), "date");
        assertTipo(habitaciones.get("hasta"), "date");

        Map<String, Element> reservas = mapearInputsPorId(WEBAPP_DIR.resolve("reservas.xhtml"));
        assertTipo(reservas.get("checkin"), "date");
        assertTipo(reservas.get("checkout"), "date");
        assertTipo(reservas.get("huespedes"), "number");
        assertTipo(reservas.get("extras"), "number");
        assertTipo(reservas.get("busqCheckin"), "date");
        assertTipo(reservas.get("busqCheckout"), "date");
        assertTipo(reservas.get("busqHuespedes"), "number");
        assertTipo(reservas.get("resCheckin"), "date");
        assertTipo(reservas.get("resCheckout"), "date");
        assertTipo(reservas.get("resHuespedes"), "number");
        assertTipo(reservas.get("resExtras"), "number");

        Map<String, Element> recepcion = mapearInputsPorId(WEBAPP_DIR.resolve("recepcion.xhtml"));
        assertTipo(recepcion.get("monto"), "number");
        assertEquals("0.01", attrPt(recepcion.get("monto"), "step"));
        assertTipo(recepcion.get("consumos"), "number");
        assertEquals("0", attrPt(recepcion.get("consumos"), "min"));

        Map<String, Element> usuarios = mapearInputsPorId(WEBAPP_DIR.resolve("usuarios.xhtml"));
        assertTipo(usuarios.get("email"), "email");
        assertTipo(usuarios.get("telefono"), "tel");

        Map<String, Element> reportes = mapearInputsPorId(WEBAPP_DIR.resolve("reportes.xhtml"));
        assertTipo(reportes.get("fechaInicio"), "date");
        assertTipo(reportes.get("fechaFin"), "date");
    }

    @Test
    @DisplayName("Los valores generados por inputs HTML5 number y date son compatibles con JSF y LocalDate al guardar/actualizar")
    void html5PayloadsShouldConvertCleanlyForJsfAndLocalDate() {
        FacesContext fc = Mockito.mock(FacesContext.class);
        UIViewRoot viewRoot = Mockito.mock(UIViewRoot.class);
        Mockito.when(viewRoot.getLocale()).thenReturn(java.util.Locale.forLanguageTag("es-PE"));
        Mockito.when(fc.getViewRoot()).thenReturn(viewRoot);
        UIComponent input = Mockito.mock(UIComponent.class);

        BigDecimalConverter decimalConv = new BigDecimalConverter();
        Object monto = decimalConv.getAsObject(fc, input, "180.50");
        assertEquals(new BigDecimal("180.50"), monto);
        assertEquals("180.50", decimalConv.getAsString(fc, input, new BigDecimal("180.50")));

        IntegerConverter intConv = new IntegerConverter();
        Object piso = intConv.getAsObject(fc, input, "3");
        assertEquals(3, piso);
        assertEquals("3", intConv.getAsString(fc, input, 3));

        LocalDate fecha = ValidadorCampos.parsearFechaIso("2026-12-20", "fecha de check-in");
        assertEquals("2026-12-20", fecha.toString());
    }

    private static Document parsearXml(Path path) throws Exception {
        DocumentBuilderFactory dbf = DocumentBuilderFactory.newInstance();
        dbf.setNamespaceAware(true);
        return dbf.newDocumentBuilder().parse(path.toFile());
    }

    private static Map<String, Element> mapearInputsPorId(Path vista) throws Exception {
        Document doc = parsearXml(vista);
        NodeList lista = doc.getElementsByTagNameNS(NS_HTML, "inputText");
        Map<String, Element> mapa = new HashMap<>();
        for (int i = 0; i < lista.getLength(); i++) {
            Element el = (Element) lista.item(i);
            String id = el.getAttribute("id");
            if (!id.isEmpty()) {
                mapa.putIfAbsent(id, el);
            }
        }
        return mapa;
    }

    private static boolean tieneHijoConvertidorIncompatible(Element el) {
        NodeList hijos = el.getChildNodes();
        for (int i = 0; i < hijos.getLength(); i++) {
            Node n = hijos.item(i);
            if (n instanceof Element child && NS_CORE.equals(child.getNamespaceURI())) {
                String local = child.getLocalName();
                if ("convertNumber".equals(local) || "convertDateTime".equals(local)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static void assertTipo(Element el, String esperado) {
        assertNotNull(el, "Falta input esperado en la vista.");
        assertEquals(esperado, attrPt(el, "type"));
    }

    private static String attrPt(Element el, String nombre) {
        assertNotNull(el);
        return el.getAttributeNS(NS_PASSTHROUGH, nombre);
    }

    private static boolean hasPattern(Element el) {
        return el != null && !attrPt(el, "pattern").isEmpty();
    }
}
