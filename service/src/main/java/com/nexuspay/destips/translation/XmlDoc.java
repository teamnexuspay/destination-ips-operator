package com.nexuspay.destips.translation;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.Transformer;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

/**
 * A parsed ISO 20022 message, navigated by local names (namespace-agnostic), for reading and changing a few fields.
 * Parsing refuses DTDs. Paths: the first element named {@code path[0]} anywhere, then each next name as a direct child.
 */
public final class XmlDoc {

    private final Document doc;

    private XmlDoc(Document doc) {
        this.doc = doc;
    }

    public static XmlDoc parse(byte[] xml) {
        try {
            DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
            f.setNamespaceAware(true);
            f.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            f.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            f.setExpandEntityReferences(false);
            return new XmlDoc(f.newDocumentBuilder().parse(new ByteArrayInputStream(xml)));
        } catch (Exception e) {
            throw new IllegalArgumentException("not XML: " + e.getMessage(), e);
        }
    }

    public Element root() {
        return doc.getDocumentElement();
    }

    /** The element at the path under the root, if any. */
    public Optional<Element> first(String... path) {
        return first(root(), path);
    }

    public static Optional<Element> first(Element from, String... path) {
        NodeList candidates = from.getElementsByTagNameNS("*", path[0]);
        for (int i = 0; i < candidates.getLength(); i++) {
            Element e = (Element) candidates.item(i);
            for (int p = 1; p < path.length && e != null; p++) {
                e = child(e, path[p]);
            }
            if (e != null) {
                return Optional.of(e);
            }
        }
        return Optional.empty();
    }

    /** Every element with this local name, in document order. */
    public List<Element> all(String localName) {
        NodeList list = root().getElementsByTagNameNS("*", localName);
        List<Element> out = new ArrayList<>(list.getLength());
        for (int i = 0; i < list.getLength(); i++) {
            out.add((Element) list.item(i));
        }
        return out;
    }

    public String text(String... path) {
        return first(path).map(e -> e.getTextContent().trim()).orElse(null);
    }

    public static String text(Element from, String... path) {
        return first(from, path).map(e -> e.getTextContent().trim()).orElse(null);
    }

    /** Sets the text of an existing element; false if the path does not exist. */
    public boolean set(String value, String... path) {
        Optional<Element> e = first(path);
        e.ifPresent(el -> el.setTextContent(value));
        return e.isPresent();
    }

    public byte[] bytes() {
        try {
            TransformerFactory tf = TransformerFactory.newInstance();
            tf.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            Transformer t = tf.newTransformer();
            t.setOutputProperty(OutputKeys.ENCODING, "UTF-8");
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            t.transform(new DOMSource(doc), new StreamResult(out));
            return out.toByteArray();
        } catch (Exception e) {
            throw new IllegalStateException("cannot write XML", e);
        }
    }

    private static Element child(Element parent, String localName) {
        for (Node n = parent.getFirstChild(); n != null; n = n.getNextSibling()) {
            if (n instanceof Element e && localName.equals(e.getLocalName())) {
                return e;
            }
        }
        return null;
    }

    /** Escapes text for an XML element. */
    public static String escape(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }
}
