package com.dkostin.dendy;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.NamedNodeMap;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import javax.xml.parsers.DocumentBuilderFactory;
import java.io.InputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Headless verification that every FXML view parses cleanly and all fx:id fields,
 * #eventHandler methods, and @resource image URLs match their controller and classpath.
 */
class FxmlBindingIntegrityTest {

    private static final String FXML_NS = "http://javafx.com/fxml/1";

    @ParameterizedTest
    @ValueSource(strings = {"/Main.fxml", "/GameRootParent.fxml", "/ConstructMap.fxml"})
    void fxmlBindingsAndAssetsMatchController(String fxmlResource) throws Exception {
        try (InputStream is = getClass().getResourceAsStream(fxmlResource)) {
            assertNotNull(is, "Missing FXML resource: " + fxmlResource);

            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(true);
            Document doc = factory.newDocumentBuilder().parse(is);

            Element root = doc.getDocumentElement();
            assertEquals("820.0", root.getAttribute("prefWidth"),
                fxmlResource + " must use fixed 820.0 logical width");
            assertEquals("600.0", root.getAttribute("prefHeight"),
                fxmlResource + " must use fixed 600.0 logical height");

            String controllerName = root.getAttributeNS(FXML_NS, "controller");
            assertFalse(controllerName.isBlank(), fxmlResource + " must declare fx:controller");

            Class<?> controllerClass = Class.forName(controllerName);
            Set<String> fieldNames = new HashSet<>();
            for (Field f : controllerClass.getDeclaredFields()) {
                fieldNames.add(f.getName());
            }
            Set<String> methodNames = new HashSet<>();
            for (Method m : controllerClass.getDeclaredMethods()) {
                methodNames.add(m.getName());
            }

            verifyElementRecursive(root, fxmlResource, controllerClass, fieldNames, methodNames);
        }
    }

    private void verifyElementRecursive(
            Element el,
            String fxmlResource,
            Class<?> controllerClass,
            Set<String> fieldNames,
            Set<String> methodNames) {
        NamedNodeMap attrs = el.getAttributes();
        for (int i = 0; i < attrs.getLength(); i++) {
            Node attr = attrs.item(i);
            String localName = attr.getLocalName() != null ? attr.getLocalName() : attr.getNodeName();
            String value = attr.getNodeValue();

            if ("id".equals(localName) && FXML_NS.equals(attr.getNamespaceURI())) {
                assertTrue(
                    fieldNames.contains(value),
                    fxmlResource + ": fx:id='" + value + "' missing on " + controllerClass.getSimpleName()
                );
                if ("worldContainer".equals(value) || "canvasPane".equals(value)) {
                    assertEquals(
                        "false",
                        el.getAttribute("managed"),
                        fxmlResource + ": '" + value + "' must have managed='false' so 19x19 maps never inflate window size"
                    );
                }
            } else if (localName.startsWith("on") && value.startsWith("#")) {
                String handlerName = value.substring(1);
                assertTrue(
                    methodNames.contains(handlerName),
                    fxmlResource + ": handler '#" + handlerName + "' missing on " + controllerClass.getSimpleName()
                );
            } else if ("url".equals(localName) && value.startsWith("@")) {
                String assetPath = "/" + value.substring(1);
                assertNotNull(
                    getClass().getResource(assetPath),
                    fxmlResource + ": missing image resource " + assetPath
                );
            }
        }

        NodeList children = el.getChildNodes();
        for (int i = 0; i < children.getLength(); i++) {
            if (children.item(i) instanceof Element childEl) {
                verifyElementRecursive(childEl, fxmlResource, controllerClass, fieldNames, methodNames);
            }
        }
    }
}
