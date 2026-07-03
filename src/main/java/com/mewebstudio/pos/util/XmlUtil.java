package com.mewebstudio.pos.util;

import com.mewebstudio.pos.exception.GatewayException;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * XmlUtil.
 *
 * <p>XML utility for parsing bank XML responses to maps and building XML strings.</p>
 *
 * @author Muharrem ERİN - erin.muharrem@gmail.com
 */
public final class XmlUtil {
    private static final String XXE_DISABLE_DOCTYPE = "http://apache.org/xml/features/disallow-doctype-decl";

    /**
     * Private constructor to prevent instantiation.
     */
    private XmlUtil() {
    }

    /**
     * Parses an XML string into a nested map structure.
     *
     * <p>Elements with child elements become {@code Map<String, Object>} values.
     * Leaf elements become {@code String} values; empty strings become {@code null}.</p>
     *
     * @param xml raw XML string
     * @return nested map where child elements are represented as nested maps
     * @throws GatewayException if parsing fails
     */
    public static Map<String, Object> parseToNestedMap(String xml) {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setFeature(XXE_DISABLE_DOCTYPE, true);
            DocumentBuilder builder = factory.newDocumentBuilder();
            Document doc = builder.parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));
            return parseElementChildren(doc.getDocumentElement());
        } catch (Exception e) {
            throw new GatewayException("Failed to parse XML response: " + e.getMessage(), e);
        }
    }

    /**
     * Serializes a {@code Map<String, Object>} to an XML string with the given root element name.
     *
     * <p>Nested {@code Map} values become child elements. All other values are converted via
     * {@link Object#toString()}. {@code null} values are skipped.</p>
     *
     * @param rootElement XML root element name
     * @param data        map of element names to values (String or nested Map)
     * @return XML string
     */
    public static String mapToXml(String rootElement, Map<String, Object> data) {
        StringBuilder sb = new StringBuilder("<?xml version=\"1.0\" encoding=\"UTF-8\"?>");
        sb.append("<").append(rootElement).append(">");
        appendMapElements(sb, data);
        sb.append("</").append(rootElement).append(">");
        return sb.toString();
    }

    /**
     * Appends map entries as XML child elements to the given {@link StringBuilder}.
     *
     * @param sb   string builder receiving the XML
     * @param data map of element names to values
     */
    @SuppressWarnings("unchecked")
    private static void appendMapElements(StringBuilder sb, Map<String, Object> data) {
        if (data == null) {
            return;
        }
        for (Map.Entry<String, Object> entry : data.entrySet()) {
            if (entry.getValue() == null) {
                continue;
            }
            String tag = entry.getKey();
            if (entry.getValue() instanceof Map) {
                sb.append("<").append(tag).append(">");
                appendMapElements(sb, (Map<String, Object>) entry.getValue());
                sb.append("</").append(tag).append(">");
            } else {
                sb.append("<").append(tag).append(">")
                        .append(entry.getValue())
                        .append("</").append(tag).append(">");
            }
        }
    }

    /**
     * Converts an XML element's children into a {@code Map<String, Object>},
     * recursing into nested elements.
     *
     * @param element the parent element whose children to parse
     * @return map of child element names to their values (String or nested Map)
     */
    private static Map<String, Object> parseElementChildren(Element element) {
        Map<String, Object> result = new LinkedHashMap<>();
        NodeList children = element.getChildNodes();
        for (int i = 0; i < children.getLength(); i++) {
            Node node = children.item(i);
            if (node.getNodeType() != Node.ELEMENT_NODE) {
                continue;
            }
            Element child = (Element) node;
            boolean hasChildElements = false;
            NodeList grandChildren = child.getChildNodes();
            for (int j = 0; j < grandChildren.getLength(); j++) {
                if (grandChildren.item(j).getNodeType() == Node.ELEMENT_NODE) {
                    hasChildElements = true;
                    break;
                }
            }
            if (hasChildElements) {
                result.put(child.getNodeName(), parseElementChildren(child));
            } else {
                String text = child.getTextContent().trim();
                result.put(child.getNodeName(), text.isEmpty() ? null : text);
            }
        }
        return result;
    }
}
