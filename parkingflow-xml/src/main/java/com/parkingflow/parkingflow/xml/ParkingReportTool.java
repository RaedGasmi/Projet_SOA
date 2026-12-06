package com.parkingflow.parkingflow.xml;

import org.w3c.dom.Document;
import org.w3c.dom.NodeList;
import org.xml.sax.ErrorHandler;
import org.xml.sax.SAXException;
import org.xml.sax.SAXParseException;

import javax.xml.XMLConstants;
import javax.xml.namespace.NamespaceContext;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.stream.StreamSource;
import javax.xml.validation.Schema;
import javax.xml.validation.SchemaFactory;
import javax.xml.validation.Validator;
import javax.xml.xpath.XPath;
import javax.xml.xpath.XPathConstants;
import javax.xml.xpath.XPathExpressionException;
import javax.xml.xpath.XPathFactory;
import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;

/** XSD validation + XPath queries (JAXP) on parking-report.xml. */
public class ParkingReportTool {

    public static final String NS = "http://parkingflow.tn/report";

    public record ValidationResult(boolean valid, List<String> messages) {}

    /** numeric = true: the expression returns a number (sum, count...). */
    public record XPathQuery(String label, String expression, boolean numeric) {
        @Override public String toString() { return label; }
    }

    public static final List<XPathQuery> PREDEFINED = List.of(
        new XPathQuery("Available electric spots",
            "//pf:spot[pf:type='ELECTRIC' and pf:status='AVAILABLE']/pf:code", false),
        new XPathQuery("License plates of OPEN tickets",
            "//pf:ticket[@status='OPEN']/pf:licensePlate", false),
        new XPathQuery("Total revenue (CLOSED tickets)",
            "sum(//pf:ticket[@status='CLOSED']/pf:amountPaid)", true),
        new XPathQuery("VIP revenue (CLOSED tickets)",
            "sum(//pf:ticket[@status='CLOSED'][pf:spotCode = //pf:spot[pf:type='VIP']/pf:code]/pf:amountPaid)", true),
        new XPathQuery("Subscribed vehicles",
            "//pf:vehicle[pf:hasSubscription='true']/pf:licensePlate", false),
        new XPathQuery("Number of spots under maintenance",
            "count(//pf:spot[pf:status='MAINTENANCE'])", true)
    );

    private static final NamespaceContext NS_CONTEXT = new NamespaceContext() {
        @Override public String getNamespaceURI(String prefix) {
            return "pf".equals(prefix) ? NS : XMLConstants.NULL_NS_URI;
        }
        @Override public String getPrefix(String uri) { return NS.equals(uri) ? "pf" : null; }
        @Override public Iterator<String> getPrefixes(String uri) {
            return NS.equals(uri) ? List.of("pf").iterator() : List.<String>of().iterator();
        }
    };

    /** Validates the XML against the XSD and collects every error with line/column. */
    public ValidationResult validate(URL xml, URL xsd) {
        List<String> messages = new ArrayList<>();
        try {
            SchemaFactory sf = SchemaFactory.newInstance(XMLConstants.W3C_XML_SCHEMA_NS_URI);
            sf.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            Schema schema = sf.newSchema(xsd);
            Validator validator = schema.newValidator();
            validator.setErrorHandler(new ErrorHandler() {
                @Override public void warning(SAXParseException e)    { add(e, "Warning"); }
                @Override public void error(SAXParseException e)      { add(e, "Error"); }
                @Override public void fatalError(SAXParseException e) throws SAXException { throw e; }
                private void add(SAXParseException e, String level) {
                    messages.add(String.format("%s (line %d, col %d): %s",
                        level, e.getLineNumber(), e.getColumnNumber(), e.getMessage()));
                }
            });
            validator.validate(new StreamSource(xml.toExternalForm()));
        } catch (SAXParseException e) {
            messages.add(String.format("Fatal error (line %d, col %d): %s",
                e.getLineNumber(), e.getColumnNumber(), e.getMessage()));
        } catch (SAXException | IOException e) {
            messages.add("Error: " + e.getMessage());
        }
        return new ValidationResult(messages.isEmpty(), messages);
    }

    /** Parses the XML into a namespace-aware DOM (required for XPath with a prefix). */
    public Document parse(URL xml) throws Exception {
        DocumentBuilderFactory f = DocumentBuilderFactory.newInstance();
        f.setNamespaceAware(true);
        f.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
        try (InputStream in = xml.openStream()) {
            return f.newDocumentBuilder().parse(in);
        }
    }

    public List<String> evaluate(Document doc, XPathQuery q) throws XPathExpressionException {
        XPath xp = newXPath();
        if (q.numeric()) {
            double d = (Double) xp.evaluate(q.expression(), doc, XPathConstants.NUMBER);
            return List.of(d == Math.rint(d) && q.expression().startsWith("count")
                    ? String.valueOf((long) d) : String.format(Locale.ROOT, "%.2f", d));
        }
        return nodesToText((NodeList) xp.evaluate(q.expression(), doc, XPathConstants.NODESET));
    }

    /** Free XPath expression typed by the user (tab 3 of the GUI). */
    public List<String> evaluateFree(Document doc, String expression) throws XPathExpressionException {
        XPath xp = newXPath();
        try {
            return nodesToText((NodeList) xp.evaluate(expression, doc, XPathConstants.NODESET));
        } catch (XPathExpressionException notANodeSet) {
            return List.of(xp.evaluate(expression, doc));   // number, boolean or string
        }
    }

    private XPath newXPath() {
        XPath xp = XPathFactory.newInstance().newXPath();
        xp.setNamespaceContext(NS_CONTEXT);
        return xp;
    }

    private List<String> nodesToText(NodeList nodes) {
        List<String> out = new ArrayList<>();
        for (int i = 0; i < nodes.getLength(); i++) {
            out.add(nodes.item(i).getTextContent().trim().replaceAll("\\s+", " "));
        }
        return out;
    }

    /** Console demo (handy for report screenshots). */
    public static void main(String[] args) throws Exception {
        URL xsd = ParkingReportTool.class.getResource("/parking-report.xsd");
        ParkingReportTool tool = new ParkingReportTool();
        for (String file : new String[] {"/parking-report.xml", "/parking-report-invalid.xml"}) {
            URL xml = ParkingReportTool.class.getResource(file);
            ValidationResult r = tool.validate(xml, xsd);
            System.out.println("== " + file + " -> " + (r.valid() ? "VALID" : "INVALID"));
            r.messages().forEach(m -> System.out.println("   - " + m));
        }
        Document doc = tool.parse(ParkingReportTool.class.getResource("/parking-report.xml"));
        System.out.println("\n== XPath queries on parking-report.xml");
        for (XPathQuery q : PREDEFINED) {
            System.out.println(q.label() + " -> " + tool.evaluate(doc, q));
        }
    }
}
