package com.nexuspay.destips.iso20022;

import jakarta.xml.bind.JAXBContext;
import jakarta.xml.bind.JAXBElement;
import jakarta.xml.bind.JAXBException;
import jakarta.xml.bind.Marshaller;
import jakarta.xml.bind.Unmarshaller;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import javax.xml.namespace.QName;
import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;

/**
 * Reads and writes Nexus messages as the JAXB classes generated from the XSDs
 * ({@code com.nexuspay.destips.iso20022.<message>.<direction>}). Each XSD's root is
 * {@code Document}, so the generated type is {@code ...iso20022.pacs008.inbound.Document}.
 *
 * <pre>{@code
 * var xml = IsoXml.write(NexusMessage.PACS_008_INBOUND, doc);              // validated against the XSD
 * Document in = IsoXml.read(NexusMessage.PACS_008_OUTBOUND, bytes, Document.class);
 * }</pre>
 *
 * Both methods validate against the XSD and fail with {@link InvalidMessageException} on errors.
 */
public final class IsoXml {

    private static final Map<String, JAXBContext> CONTEXTS = new ConcurrentHashMap<>();
    private static final XsdValidator VALIDATOR = XsdValidator.load();

    private IsoXml() { }

    /** Parses and validates a message into its generated {@code Document} type. */
    public static <T> T read(NexusMessage message, byte[] xml, Class<T> documentType) {
        ValidationResult result = VALIDATOR.validate(xml, message);
        if (!result.valid()) throw new InvalidMessageException(result);
        XMLInputFactory f = XMLInputFactory.newFactory();
        f.setProperty(XMLInputFactory.SUPPORT_DTD, false);
        f.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, false);
        try {
            XMLStreamReader reader = f.createXMLStreamReader(new ByteArrayInputStream(xml));
            Unmarshaller u = context(message).createUnmarshaller();
            JAXBElement<T> element = u.unmarshal(reader, documentType);
            return element.getValue();
        } catch (JAXBException | XMLStreamException e) {
            throw new IllegalArgumentException("Cannot read " + message.messageName() + ": " + e.getMessage(), e);
        }
    }

    /** Serialises a generated {@code Document} as UTF-8 XML and validates it. */
    public static <T> byte[] write(NexusMessage message, T document) {
        @SuppressWarnings("unchecked")
        Class<T> type = (Class<T>) document.getClass();
        JAXBElement<T> root = new JAXBElement<>(new QName(message.namespace(), "Document"), type, document);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try {
            Marshaller m = context(message).createMarshaller();
            m.setProperty(Marshaller.JAXB_ENCODING, "UTF-8");
            m.setProperty(Marshaller.JAXB_FORMATTED_OUTPUT, Boolean.TRUE);
            m.marshal(root, out);
        } catch (JAXBException e) {
            throw new IllegalArgumentException("Cannot write " + message.messageName() + ": " + e.getMessage(), e);
        }
        byte[] xml = out.toByteArray();
        ValidationResult result = VALIDATOR.validate(xml, message);
        if (!result.valid()) throw new InvalidMessageException(result);
        return xml;
    }

    private static JAXBContext context(NexusMessage message) {
        return CONTEXTS.computeIfAbsent(message.jaxbPackage(), pkg -> {
            try {
                return JAXBContext.newInstance(pkg, IsoXml.class.getClassLoader());
            } catch (JAXBException e) {
                throw new IllegalStateException("No JAXB classes for " + pkg + "; run ./gradlew generateJaxb", e);
            }
        });
    }

    /** A message that fails its Nexus XSD. Inbound, Nexus answers this with HTTP 400. */
    public static final class InvalidMessageException extends RuntimeException {
        private static final long serialVersionUID = 1L;
        private final transient ValidationResult result;

        public InvalidMessageException(ValidationResult result) {
            super(result.message().map(NexusMessage::xsdFileName).orElse("unknown message")
                    + " invalid: " + result.errors());
            this.result = result;
        }

        public ValidationResult result() { return result; }
    }
}
