/*
 * Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.ecosystems.radar.facility.xml;

import com.ecosystems.radar.feature.exception.TestFailureException;
import com.ecosystems.radar.scansteps.model.ScanContext;
import com.ecosystems.radar.scansteps.repository.TestStepResourcesRepository;
import java.io.ByteArrayInputStream;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import javax.xml.XMLConstants;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.transform.OutputKeys;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import javax.xml.xpath.XPathConstants;
import javax.xml.xpath.XPathFactory;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.w3c.dom.Document;
import org.w3c.dom.Node;

@Service
@RequiredArgsConstructor
public class XmlAssertionsService {

    private final TestStepResourcesRepository resources;

    public Document body(ScanContext context) {
        Object body = context.body();
        if (body == null) {
            throw new TestFailureException("no response body recorded");
        }
        String xml = body instanceof String string ? string : String.valueOf(body);
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setNamespaceAware(true);
            return factory.newDocumentBuilder().parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new TestFailureException("body is not valid XML: " + e.getMessage());
        }
    }

    public String at(Document document, String xpath) {
        try {
            Node node = (Node) XPathFactory.newInstance().newXPath().evaluate(xpath, document, XPathConstants.NODE);
            if (node == null) {
                throw new TestFailureException("XML path not found: " + xpath);
            }
            return node.getTextContent();
        } catch (TestFailureException e) {
            throw e;
        } catch (Exception e) {
            throw new TestFailureException("invalid XML path '" + xpath + "': " + e.getMessage());
        }
    }

    public void equalsResource(ScanContext context, String resource) {
        Document expected = parse(resources.readFile(resource), resource);
        Document actual = body(context);
        if (!canonical(actual).equals(canonical(expected))) {
            throw new TestFailureException("XML body does not equal resource '" + resource + "'");
        }
    }

    public void pathEquals(ScanContext context, String xpath, String expected) {
        String actual = at(body(context), xpath);
        if (!actual.equals(expected)) {
            throw new TestFailureException("expected XML path \"" + xpath + "\" to equal \""
                    + expected + "\" but was \"" + actual + "\"");
        }
    }

    public void pathNotEmpty(ScanContext context, String xpath) {
        if (at(body(context), xpath).isBlank()) {
            throw new TestFailureException("expected XML path \"" + xpath + "\" to be non-empty");
        }
    }

    private Document parse(String xml, String source) {
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setNamespaceAware(true);
            return factory.newDocumentBuilder().parse(new ByteArrayInputStream(xml.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new TestFailureException("cannot parse XML resource '" + source + "': " + e.getMessage());
        }
    }

    private String canonical(Document document) {
        try {
            TransformerFactory factory = TransformerFactory.newInstance();
            factory.setFeature(XMLConstants.FEATURE_SECURE_PROCESSING, true);
            var transformer = factory.newTransformer();
            transformer.setOutputProperty(OutputKeys.OMIT_XML_DECLARATION, "yes");
            StringWriter writer = new StringWriter();
            transformer.transform(new DOMSource(document), new StreamResult(writer));
            return writer.toString();
        } catch (Exception e) {
            throw new TestFailureException("cannot normalize XML: " + e.getMessage());
        }
    }
}
