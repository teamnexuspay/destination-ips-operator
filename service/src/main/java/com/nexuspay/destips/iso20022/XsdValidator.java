package com.nexuspay.destips.iso20022;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import javax.xml.XMLConstants;
import javax.xml.stream.XMLInputFactory;
import javax.xml.stream.XMLStreamConstants;
import javax.xml.stream.XMLStreamException;
import javax.xml.stream.XMLStreamReader;
import javax.xml.transform.stream.StreamSource;
import javax.xml.validation.Schema;
import javax.xml.validation.SchemaFactory;
import javax.xml.validation.Validator;
import org.xml.sax.ErrorHandler;
import org.xml.sax.SAXException;
import org.xml.sax.SAXParseException;

/**
 * Validates Nexus ISO 20022 messages against the restrictive Nexus XSDs. The profile is chosen
 * from the {@code Document} namespace and the direction, as in {@code contracts/tools/validate.py}.
 * Uses only the JDK ({@code javax.xml.validation}). Instances are thread-safe; compiled schemas
 * are cached. External DTDs and schemas are never fetched.
 *
 * <p>The XSD covers structure and formats only. Runtime rules (duplicates, quote matching,
 * correlation, code-set membership, the 8-decimal exchange rate) are checked by Nexus after
 * HTTP 202 and need their own tests; see {@link ExchangeRates} and {@link MessageIds}.
 */
public final class XsdValidator {

    private static final String CLASSPATH_DIR = "nexus/xsd/";

    private final Map<NexusMessage, Schema> schemas = new EnumMap<>(NexusMessage.class);

    private XsdValidator(Map<NexusMessage, Schema> schemas) {
        this.schemas.putAll(schemas);
    }

    /** Loads all 17 XSDs from the classpath ({@code nexus/xsd/}, copied from {@code contracts/xsd} by the build). */
    public static XsdValidator load() {
        return load(m -> XsdValidator.class.getClassLoader().getResource(CLASSPATH_DIR + m.xsdFileName()));
    }

    /** Loads the XSDs from a directory, e.g. {@code contracts/xsd}. */
    public static XsdValidator load(java.nio.file.Path xsdDir) {
        return load(m -> {
            try {
                return xsdDir.resolve(m.xsdFileName()).toUri().toURL();
            } catch (java.net.MalformedURLException e) {
                throw new IllegalStateException(e);
            }
        });
    }

    private static XsdValidator load(java.util.function.Function<NexusMessage, URL> locate) {
        SchemaFactory factory = SchemaFactory.newInstance(XMLConstants.W3C_XML_SCHEMA_NS_URI);
        try {
            factory.setProperty(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            factory.setProperty(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
        } catch (SAXException e) {
            throw new IllegalStateException("XML schema factory does not support secure settings", e);
        }
        Map<NexusMessage, Schema> loaded = new EnumMap<>(NexusMessage.class);
        for (NexusMessage m : NexusMessage.values()) {
            URL url = locate.apply(m);
            if (url == null) {
                throw new IllegalStateException("Missing XSD " + m.xsdFileName());
            }
            try {
                loaded.put(m, factory.newSchema(url));
            } catch (SAXException e) {
                throw new IllegalStateException("Cannot compile " + m.xsdFileName() + ": " + e.getMessage(), e);
            }
        }
        return new XsdValidator(loaded);
    }

    /** Validates a message, picking the profile from its namespace and the given direction. */
    public ValidationResult validate(byte[] xml, Direction direction) {
        Optional<NexusMessage> message = rootNamespace(xml).flatMap(ns -> NexusMessage.of(ns, direction));
        if (message.isEmpty()) {
            return new ValidationResult(Optional.empty(),
                    List.of(new ValidationResult.Error(0, 0, "No Nexus " + direction.xsdSuffix()
                            + " XSD for root namespace " + rootNamespace(xml).orElse("(unreadable)"))));
        }
        return validate(xml, message.get());
    }

    /** Validates a message against one specific profile. */
    public ValidationResult validate(byte[] xml, NexusMessage message) {
        List<ValidationResult.Error> errors = new ArrayList<>();
        Validator validator = schemas.get(message).newValidator();
        try {
            validator.setProperty(XMLConstants.ACCESS_EXTERNAL_DTD, "");
            validator.setProperty(XMLConstants.ACCESS_EXTERNAL_SCHEMA, "");
        } catch (SAXException e) {
            throw new IllegalStateException(e);
        }
        validator.setErrorHandler(new ErrorHandler() {
            @Override public void warning(SAXParseException e) { }
            @Override public void error(SAXParseException e) { errors.add(toError(e)); }
            @Override public void fatalError(SAXParseException e) { errors.add(toError(e)); }
        });
        try {
            validator.validate(new StreamSource(new ByteArrayInputStream(xml)));
        } catch (SAXParseException e) {
            if (errors.isEmpty()) errors.add(toError(e));
        } catch (SAXException | IOException e) {
            errors.add(new ValidationResult.Error(0, 0, e.getMessage()));
        }
        return new ValidationResult(Optional.of(message), errors);
    }

    private static ValidationResult.Error toError(SAXParseException e) {
        return new ValidationResult.Error(e.getLineNumber(), e.getColumnNumber(), e.getMessage());
    }

    /** Namespace of the root element, read with StAX and DTDs switched off. */
    static Optional<String> rootNamespace(byte[] xml) {
        XMLInputFactory f = XMLInputFactory.newFactory();
        f.setProperty(XMLInputFactory.SUPPORT_DTD, false);
        f.setProperty(XMLInputFactory.IS_SUPPORTING_EXTERNAL_ENTITIES, false);
        try (InputStream in = new ByteArrayInputStream(xml)) {
            XMLStreamReader r = f.createXMLStreamReader(in);
            try {
                while (r.hasNext()) {
                    if (r.next() == XMLStreamConstants.START_ELEMENT) {
                        return Optional.ofNullable(r.getNamespaceURI());
                    }
                }
            } finally {
                r.close();
            }
        } catch (XMLStreamException | IOException e) {
            return Optional.empty();
        }
        return Optional.empty();
    }
}
