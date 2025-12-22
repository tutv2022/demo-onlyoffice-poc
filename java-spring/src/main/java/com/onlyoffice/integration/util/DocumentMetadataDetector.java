/**
 *
 * (c) Copyright Ascensio System SIA 2025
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
 *
 */

package com.onlyoffice.integration.util;

import lombok.Getter;
import lombok.Setter;
import org.apache.poi.hpsf.DocumentSummaryInformation;
import org.apache.poi.hpsf.SummaryInformation;
import org.apache.poi.hwpf.HWPFDocument;
import org.apache.poi.ooxml.POIXMLProperties;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDDocumentInformation;
import org.apache.pdfbox.pdmodel.common.PDMetadata;
import org.apache.xmpbox.XMPMetadata;
import org.apache.xmpbox.schema.DublinCoreSchema;
import org.apache.xmpbox.schema.XMPBasicSchema;
import org.apache.xmpbox.xml.DomXmpParser;
import org.apache.xmpbox.xml.XmpSerializer;
import org.springframework.stereotype.Component;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import org.w3c.dom.Document;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;

/**
 * Utility class for detecting document metadata, particularly
 * the application that created a DOC or DOCX file.
 */
@Component
public final class DocumentMetadataDetector {

    /**
     * Buffer size for reading ZIP entries.
     */
    private static final int ZIP_BUFFER_SIZE = 8192;

    /**
     * Private constructor to prevent instantiation.
     */
    private DocumentMetadataDetector() {
        // Utility class
    }

    /**
     * Information about the application that created the document.
     */
    @Getter
    @Setter
    public static class ApplicationInfo {
        private String application;
        private String version;
        private String company;

        /**
         * Default constructor.
         */
        public ApplicationInfo() {
            // Default constructor
        }
    }

    /**
     * Result of metadata inspection for DOCX files.
     */
    @Getter
    @Setter
    public static class MetadataInspectionResult {
        private Map<String, String> appProperties;
        private Map<String, String> coreProperties;
        private List<String> allMetadataFiles;
        private Map<String, Map<String, String>> allProperties;
        private boolean hasProducer;
        private boolean hasApplication;
        private String producerValue;
        private String applicationValue;

        /**
         * Default constructor.
         */
        public MetadataInspectionResult() {
            appProperties = new HashMap<>();
            coreProperties = new HashMap<>();
            allMetadataFiles = new ArrayList<>();
            allProperties = new HashMap<>();
        }
    }

    /**
     * Detects if a file is OOXML format (.docx) or OLE2 format (.doc).
     *
     * @param filePath the path to the file
     * @return true if OOXML, false if OLE2
     */
    private static boolean isOOXMLFormat(final Path filePath) {
        String fileName = filePath.getFileName().toString().toLowerCase();
        return fileName.endsWith(".docx") || fileName.endsWith(".xlsx")
               || fileName.endsWith(".pptx");
    }

    /**
     * Detects if a file is PDF format (.pdf).
     *
     * @param filePath the path to the file
     * @return true if PDF, false otherwise
     */
    private static boolean isPDFFormat(final Path filePath) {
        String fileName = filePath.getFileName().toString().toLowerCase();
        return fileName.endsWith(".pdf");
    }

    /**
     * Gets application information from a DOCX file (OOXML format).
     *
     * @param filePath the path to the DOCX file
     * @return ApplicationInfo containing application name, version, and company
     * @throws IOException if the file cannot be read
     */
    private static ApplicationInfo getApplicationInfoFromOOXML(final Path filePath)
            throws IOException {
        try (FileInputStream fis = new FileInputStream(filePath.toFile());
             XWPFDocument document = new XWPFDocument(fis)) {

            POIXMLProperties props = document.getProperties();
            POIXMLProperties.ExtendedProperties extendedProps = props.getExtendedProperties();

            ApplicationInfo info = new ApplicationInfo();
            info.setApplication(extendedProps.getApplication());
            info.setVersion(extendedProps.getAppVersion());
            info.setCompany(extendedProps.getCompany());

            return info;
        }
    }

    /**
     * Gets application information from a DOC file (OLE2 format).
     *
     * @param filePath the path to the DOC file
     * @return ApplicationInfo containing application name, version, and company
     * @throws IOException if the file cannot be read
     */
    private static ApplicationInfo getApplicationInfoFromOLE2(final Path filePath)
            throws IOException {
        try (FileInputStream fis = new FileInputStream(filePath.toFile());
             HWPFDocument document = new HWPFDocument(fis)) {

            SummaryInformation summaryInfo = document.getSummaryInformation();
            DocumentSummaryInformation docSummaryInfo = document.getDocumentSummaryInformation();

            ApplicationInfo info = new ApplicationInfo();
            if (summaryInfo != null) {
                // For OLE2 format, application info is in SummaryInformation
                String application = summaryInfo.getApplicationName();
                if (application == null || application.isEmpty()) {
                    // Fallback: default for .doc files
                    application = "Microsoft Word";
                }
                info.setApplication(application);
                info.setVersion(summaryInfo.getRevNumber());
            } else {
                // If no summary info, return defaults
                info.setApplication("Microsoft Word");
                info.setVersion(null);
            }

            // Company information is in DocumentSummaryInformation
            if (docSummaryInfo != null) {
                info.setCompany(docSummaryInfo.getCompany());
            } else {
                info.setCompany(null);
            }

            return info;
        }
    }

    /**
     * Gets application information from a PDF file.
     *
     * @param filePath the path to the PDF file
     * @return ApplicationInfo containing application name, version, and company
     * @throws IOException if the file cannot be read
     */
    public static ApplicationInfo getApplicationInfoFromPDF(final Path filePath)
            throws IOException {
        try (PDDocument document = PDDocument.load(filePath.toFile())) {
            PDDocumentInformation info = document.getDocumentInformation();

            ApplicationInfo appInfo = new ApplicationInfo();

            // PDF Creator (application that created the PDF)
            appInfo.setApplication(info.getCreator());

            // PDF Producer (application that produced the PDF)
            // If Creator is null, use Producer
            if (appInfo.getApplication() == null || appInfo.getApplication().isEmpty()) {
                appInfo.setApplication(info.getProducer());
            }

            // PDF version (getVersion returns float, default is 1.0f)
            float pdfVersion = document.getVersion();
            appInfo.setVersion(pdfVersion > 0 ? String.valueOf(pdfVersion) : null);

            // Company/Subject (PDF doesn't have a direct "company" field)
            // We can use Subject or Author as alternatives
            appInfo.setCompany(info.getSubject());

            return appInfo;
        }
    }

    /**
     * Gets application information from a DOC, DOCX, or PDF file.
     * Automatically detects the file format and uses the appropriate parser.
     *
     * @param filePath the path to the file
     * @return ApplicationInfo containing application name, version, and company
     * @throws IOException if the file cannot be read or is in an unsupported format
     */
    public static ApplicationInfo getApplicationInfo(final Path filePath) throws IOException {
        // Check PDF first
        if (isPDFFormat(filePath)) {
            try {
                return getApplicationInfoFromPDF(filePath);
            } catch (Exception e) {
                throw new IOException("Failed to read PDF file: " + e.getMessage(), e);
            }
        }

        // Then check OOXML format
        if (isOOXMLFormat(filePath)) {
            try {
                return getApplicationInfoFromOOXML(filePath);
            } catch (Exception e) {
                // If OOXML parsing fails, might be corrupted or wrong format
                throw new IOException("Failed to read OOXML file: " + e.getMessage(), e);
            }
        } else {
            // Try OLE2 format
            try {
                return getApplicationInfoFromOLE2(filePath);
            } catch (Exception e) {
                // If OLE2 parsing fails, try OOXML as fallback
                // (some files might have wrong extension)
                try {
                    return getApplicationInfoFromOOXML(filePath);
                } catch (Exception e2) {
                    throw new IOException("Failed to read document file. "
                            + "Tried OLE2: " + e.getMessage()
                            + ", Tried OOXML: " + e2.getMessage(), e);
                }
            }
        }
    }

    /**
     * Checks if a document was created by a specific software.
     *
     * @param filePath the path to the DOC or DOCX file
     * @param softwareName the name of the software to check for
     * @return true if the document was created by the specified software
     * @throws IOException if the file cannot be read
     */
    public static boolean isCreatedBy(final Path filePath, final String softwareName)
            throws IOException {
        ApplicationInfo info = getApplicationInfo(filePath);
        if (info.getApplication() == null) {
            return false;
        }
        return info.getApplication().toLowerCase()
                   .contains(softwareName.toLowerCase());
    }

    /**
     * Checks if a document was created by Microsoft Word.
     *
     * @param filePath the path to the DOC or DOCX file
     * @return true if created by Microsoft Word
     * @throws IOException if the file cannot be read
     */
    public static boolean isMicrosoftWord(final Path filePath) throws IOException {
        return isCreatedBy(filePath, "Microsoft Office Word")
               || isCreatedBy(filePath, "Microsoft Word");
    }

    /**
     * Checks if a document was created by LibreOffice.
     *
     * @param filePath the path to the DOC or DOCX file
     * @return true if created by LibreOffice
     * @throws IOException if the file cannot be read
     */
    public static boolean isLibreOffice(final Path filePath) throws IOException {
        return isCreatedBy(filePath, "LibreOffice");
    }

    /**
     * Checks if a document was created by OnlyOffice.
     *
     * @param filePath the path to the DOC or DOCX file
     * @return true if created by OnlyOffice
     * @throws IOException if the file cannot be read
     */
    public static boolean isOnlyOffice(final Path filePath) throws IOException {
        return isCreatedBy(filePath, "OnlyOffice")
               || isCreatedBy(filePath, "ONLYOFFICE");
    }

    /**
     * Checks if a document was created by WPS Office.
     *
     * @param filePath the path to the DOC or DOCX file
     * @return true if created by WPS Office
     * @throws IOException if the file cannot be read
     */
    public static boolean isWPSOffice(final Path filePath) throws IOException {
        return isCreatedBy(filePath, "WPS")
               || isCreatedBy(filePath, "Kingsoft");
    }

    /**
     * Checks if a document was created by Google Docs.
     *
     * @param filePath the path to the DOC or DOCX file
     * @return true if created by Google Docs
     * @throws IOException if the file cannot be read
     */
    public static boolean isGoogleDocs(final Path filePath) throws IOException {
        return isCreatedBy(filePath, "Google Docs");
    }

    /**
     * Checks if a document was created by Apache OpenOffice.
     *
     * @param filePath the path to the DOC or DOCX file
     * @return true if created by Apache OpenOffice
     * @throws IOException if the file cannot be read
     */
    public static boolean isOpenOffice(final Path filePath) throws IOException {
        return isCreatedBy(filePath, "OpenOffice");
    }

    /**
     * Checks if a PDF was created by a specific software.
     *
     * @param filePath the path to the PDF file
     * @param softwareName the name of the software to check for
     * @return true if the PDF was created by the specified software
     * @throws IOException if the file cannot be read
     */
    public static boolean isPDFCreatedBy(final Path filePath, final String softwareName)
            throws IOException {
        ApplicationInfo info = getApplicationInfoFromPDF(filePath);
        if (info.getApplication() == null) {
            return false;
        }
        return info.getApplication().toLowerCase()
                   .contains(softwareName.toLowerCase());
    }

    /**
     * Checks if a PDF was created by Adobe Acrobat.
     *
     * @param filePath the path to the PDF file
     * @return true if created by Adobe Acrobat
     * @throws IOException if the file cannot be read
     */
    public static boolean isPDFFromAdobeAcrobat(final Path filePath) throws IOException {
        return isPDFCreatedBy(filePath, "Adobe")
               || isPDFCreatedBy(filePath, "Acrobat");
    }

    /**
     * Checks if a PDF was created by LibreOffice.
     *
     * @param filePath the path to the PDF file
     * @return true if created by LibreOffice
     * @throws IOException if the file cannot be read
     */
    public static boolean isPDFFromLibreOffice(final Path filePath) throws IOException {
        return isPDFCreatedBy(filePath, "LibreOffice");
    }

    /**
     * Checks if a PDF was created by OnlyOffice.
     *
     * @param filePath the path to the PDF file
     * @return true if created by OnlyOffice
     * @throws IOException if the file cannot be read
     */
    public static boolean isPDFFromOnlyOffice(final Path filePath) throws IOException {
        return isPDFCreatedBy(filePath, "OnlyOffice")
               || isPDFCreatedBy(filePath, "ONLYOFFICE");
    }

    /**
     * Checks if a PDF was created by Microsoft.
     *
     * @param filePath the path to the PDF file
     * @return true if created by Microsoft
     * @throws IOException if the file cannot be read
     */
    public static boolean isPDFFromMicrosoft(final Path filePath) throws IOException {
        return isPDFCreatedBy(filePath, "Microsoft");
    }

    /**
     * Updates the application name in a DOCX file (OOXML format).
     *
     * @param filePath the path to the DOCX file
     * @param applicationName the new application name to set
     * @throws IOException if the file cannot be read or written
     */
    public static void setApplicationNameForOOXML(final Path filePath,
                                                   final String applicationName)
            throws IOException {
        try (FileInputStream fis = new FileInputStream(filePath.toFile());
             XWPFDocument document = new XWPFDocument(fis)) {

            POIXMLProperties props = document.getProperties();
            POIXMLProperties.ExtendedProperties extendedProps = props.getExtendedProperties();

            // Set the application name
            extendedProps.setApplication(applicationName);

            // Write back to file
            try (FileOutputStream fos = new FileOutputStream(filePath.toFile())) {
                document.write(fos);
            }
        }
    }

    /**
     * Updates the application name in a DOC file (OLE2 format).
     * Note: This only works if SummaryInformation already exists in the file.
     *
     * @param filePath the path to the DOC file
     * @param applicationName the new application name to set
     * @throws IOException if the file cannot be read or written
     */
    public static void setApplicationNameForOLE2(final Path filePath,
                                                  final String applicationName)
            throws IOException {
        try (FileInputStream fis = new FileInputStream(filePath.toFile());
             HWPFDocument document = new HWPFDocument(fis)) {

            SummaryInformation summaryInfo = document.getSummaryInformation();

            // Only update if SummaryInformation exists
            if (summaryInfo == null) {
                throw new IOException("Cannot update metadata: SummaryInformation does not exist in this DOC file. "
                        + "Metadata can only be updated if it already exists in the file.");
            }

            // Set the application name
            summaryInfo.setApplicationName(applicationName);

            // Write back to file
            try (FileOutputStream fos = new FileOutputStream(filePath.toFile())) {
                document.write(fos);
            }
        }
    }

    /**
     * Updates the application name (Creator) in a PDF file.
     *
     * @param filePath the path to the PDF file
     * @param applicationName the new application name to set
     * @throws IOException if the file cannot be read or written
     */
    public static void setApplicationNameForPDF(final Path filePath,
                                                final String applicationName)
            throws IOException {
        try (PDDocument document = PDDocument.load(filePath.toFile())) {
            PDDocumentInformation info = document.getDocumentInformation();

            // Create DocumentInformation if it doesn't exist
            if (info == null) {
                info = new PDDocumentInformation();
                document.setDocumentInformation(info);
            }

            // Set Creator (application that created the PDF)
            info.setCreator(applicationName);

            // Also set Producer (application that produced the PDF)
            info.setProducer(applicationName);

            // Save the document
            document.save(filePath.toFile());
        }
    }

    /**
     * Updates the application name in a DOC, DOCX, or PDF file.
     * Automatically detects the file format and uses the appropriate method.
     *
     * @param filePath the path to the file
     * @param applicationName the new application name to set
     * @throws IOException if the file cannot be read or written
     */
    public static void setApplicationName(final Path filePath,
                                         final String applicationName)
            throws IOException {
        if (isPDFFormat(filePath)) {
            setApplicationNameForPDF(filePath, applicationName);
        } else if (isOOXMLFormat(filePath)) {
            setApplicationNameForOOXML(filePath, applicationName);
        } else {
            setApplicationNameForOLE2(filePath, applicationName);
        }
    }

    /**
     * Updates multiple metadata fields in a DOCX file.
     *
     * @param filePath the path to the DOCX file
     * @param applicationName the new application name (can be null)
     * @param version the new version (can be null)
     * @param company the new company (can be null)
     * @throws IOException if the file cannot be read or written
     */
    public static void updateMetadataForOOXML(final Path filePath,
                                               final String applicationName,
                                               final String version,
                                               final String company)
            throws IOException {
        try (FileInputStream fis = new FileInputStream(filePath.toFile());
             XWPFDocument document = new XWPFDocument(fis)) {

            POIXMLProperties props = document.getProperties();
            POIXMLProperties.ExtendedProperties extendedProps = props.getExtendedProperties();

            if (applicationName != null) {
                extendedProps.setApplication(applicationName);
            }
            if (version != null) {
                extendedProps.setAppVersion(version);
            }
            if (company != null) {
                extendedProps.setCompany(company);
            }

            try (FileOutputStream fos = new FileOutputStream(filePath.toFile())) {
                document.write(fos);
            }
        }
    }

    /**
     * Updates multiple metadata fields in a DOC file.
     * Note: This only works if SummaryInformation/DocumentSummaryInformation already exists.
     *
     * @param filePath the path to the DOC file
     * @param applicationName the new application name (can be null)
     * @param version the new version (can be null)
     * @param company the new company (can be null)
     * @throws IOException if the file cannot be read or written
     */
    public static void updateMetadataForOLE2(final Path filePath,
                                              final String applicationName,
                                              final String version,
                                              final String company)
            throws IOException {
        try (FileInputStream fis = new FileInputStream(filePath.toFile());
             HWPFDocument document = new HWPFDocument(fis)) {

            SummaryInformation summaryInfo = document.getSummaryInformation();
            if ((applicationName != null || version != null) && summaryInfo == null) {
                throw new IOException("Cannot update metadata: SummaryInformation does not exist in this DOC file. "
                        + "Metadata can only be updated if it already exists in the file.");
            }

            if (summaryInfo != null) {
                if (applicationName != null) {
                    summaryInfo.setApplicationName(applicationName);
                }
                if (version != null) {
                    summaryInfo.setRevNumber(version);
                }
            }

            DocumentSummaryInformation docSummaryInfo = document.getDocumentSummaryInformation();
            if (company != null) {
                if (docSummaryInfo == null) {
                    throw new IOException("Cannot update company: "
                            + "DocumentSummaryInformation does not exist in this DOC file. "
                            + "Metadata can only be updated if it already exists in the file.");
                }
                docSummaryInfo.setCompany(company);
            }

            try (FileOutputStream fos = new FileOutputStream(filePath.toFile())) {
                document.write(fos);
            }
        }
    }

    /**
     * Updates multiple metadata fields in a PDF file, including XMP metadata.
     *
     * @param filePath the path to the PDF file
     * @param applicationName the new application name (Creator/Producer/CreatorTool) (can be null)
     * @param version the new PDF version (can be null, format: "1.4", "1.7", etc.)
     * @param company the new subject/company (can be null)
     * @throws IOException if the file cannot be read or written
     */
    public static void updateMetadataForPDF(final Path filePath,
                                            final String applicationName,
                                            final String version,
                                            final String company)
            throws IOException {
        try (PDDocument document = PDDocument.load(filePath.toFile())) {
            // Update basic PDF metadata
            PDDocumentInformation info = document.getDocumentInformation();

            // Create DocumentInformation if it doesn't exist
            if (info == null) {
                info = new PDDocumentInformation();
                document.setDocumentInformation(info);
            }

            if (applicationName != null) {
                // Set Creator (application that created the PDF)
                info.setCreator(applicationName);
                // Also set Producer (application that produced the PDF)
                info.setProducer(applicationName);
            }

            if (version != null) {
                try {
                    // Parse version string to float (e.g., "1.7" -> 1.7f)
                    float pdfVersion = Float.parseFloat(version);
                    document.setVersion(pdfVersion);
                } catch (NumberFormatException e) {
                    throw new IOException("Invalid PDF version format: " + version
                            + ". Expected format: '1.4', '1.7', etc.", e);
                }
            }

            if (company != null) {
                // Use Subject field for company information
                info.setSubject(company);
            }

            // Update XMP metadata (CreatorTool and Title)
            // Note: Producer in XMP is typically synced from PDDocumentInformation
            updateXMPMetadata(document, applicationName, company);

            // Save the document
            document.save(filePath.toFile());
        }
    }

    /**
     * Updates XMP metadata in a PDF document.
     *
     * @param document the PDDocument to update
     * @param applicationName the application name (CreatorTool/Producer) (can be null)
     * @param title the document title (can be null)
     * @throws IOException if the metadata cannot be updated
     */
    private static void updateXMPMetadata(final PDDocument document,
                                         final String applicationName,
                                         final String title)
            throws IOException {
        try {
            XMPMetadata xmpMetadata;
            PDMetadata pdMetadata = document.getDocumentCatalog().getMetadata();

            // Parse existing XMP metadata or create new
            if (pdMetadata != null) {
                try {
                    DomXmpParser parser = new DomXmpParser();
                    xmpMetadata = parser.parse(pdMetadata.createInputStream());
                } catch (Exception e) {
                    // If parsing fails, create new metadata
                    xmpMetadata = XMPMetadata.createXMPMetadata();
                }
            } else {
                xmpMetadata = XMPMetadata.createXMPMetadata();
            }

            // Update XMP Basic Schema (CreatorTool)
            XMPBasicSchema xmpBasic = xmpMetadata.getXMPBasicSchema();
            if (xmpBasic == null) {
                xmpBasic = xmpMetadata.createAndAddXMPBasicSchema();
            }

            if (applicationName != null) {
                xmpBasic.setCreatorTool(applicationName);
            }

            // Update Dublin Core Schema (Title)
            DublinCoreSchema dcSchema = xmpMetadata.getDublinCoreSchema();
            if (dcSchema == null) {
                dcSchema = xmpMetadata.createAndAddDublinCoreSchema();
            }

            if (title != null) {
                dcSchema.setTitle(title);
            }

            // Serialize XMP metadata to XML
            XmpSerializer serializer = new XmpSerializer();
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            serializer.serialize(xmpMetadata, baos, true);

            // Add Producer to PDF namespace in XMP XML if applicationName is provided
            byte[] xmpBytes = baos.toByteArray();
            if (applicationName != null) {
                String xmpXml = new String(xmpBytes, java.nio.charset.StandardCharsets.UTF_8);
                String pdfNamespace = "xmlns:pdf=\"http://ns.adobe.com/pdf/1.3/\"";
                String producerTag = "<pdf:Producer>" + escapeXml(applicationName) + "</pdf:Producer>";

                // Check if Producer already exists and replace it
                if (xmpXml.contains("pdf:Producer")) {
                    xmpXml = xmpXml.replaceAll(
                            "<pdf:Producer>.*?</pdf:Producer>",
                            producerTag);
                } else if (xmpXml.contains(pdfNamespace)) {
                    // Add Producer to existing PDF namespace description
                    xmpXml = xmpXml.replaceFirst(
                            "(<rdf:Description[^>]*" + pdfNamespace.replace(":", "\\:") + "[^>]*>)",
                            "$1\n        " + producerTag);
                } else if (xmpXml.contains("<rdf:Description")) {
                    // Add PDF namespace and Producer to first description
                    xmpXml = xmpXml.replaceFirst(
                            "(<rdf:Description[^>]*>)",
                            "$1\n        " + pdfNamespace + "\n        " + producerTag);
                } else {
                    // Add new description with PDF namespace
                    String newDescription = "<rdf:Description rdf:about=\"\" "
                            + pdfNamespace + ">\n        " + producerTag
                            + "\n    </rdf:Description>";
                    xmpXml = xmpXml.replace("</rdf:RDF>", "    " + newDescription + "\n</rdf:RDF>");
                }

                xmpBytes = xmpXml.getBytes(java.nio.charset.StandardCharsets.UTF_8);
            }

            // Set the updated metadata
            PDMetadata newMetadata = new PDMetadata(document);
            newMetadata.importXMPMetadata(xmpBytes);
            document.getDocumentCatalog().setMetadata(newMetadata);

        } catch (Exception e) {
            // If XMP update fails, log but don't fail the whole operation
            // Basic metadata update will still work
            throw new IOException("Failed to update XMP metadata: " + e.getMessage(), e);
        }
    }

    /**
     * Escapes XML special characters.
     *
     * @param text the text to escape
     * @return escaped text
     */
    private static String escapeXml(final String text) {
        if (text == null) {
            return "";
        }
        return text.replace("&", "&amp;")
                   .replace("<", "&lt;")
                   .replace(">", "&gt;")
                   .replace("\"", "&quot;")
                   .replace("'", "&apos;");
    }

    /**
     * Updates multiple metadata fields in a DOC, DOCX, or PDF file.
     *
     * @param filePath the path to the file
     * @param applicationName the new application name (can be null)
     * @param version the new version (can be null)
     * @param company the new company (can be null)
     * @throws IOException if the file cannot be read or written
     */
    public static void updateMetadata(final Path filePath,
                                      final String applicationName,
                                      final String version,
                                      final String company)
            throws IOException {
        if (isPDFFormat(filePath)) {
            updateMetadataForPDF(filePath, applicationName, version, company);
        } else if (isOOXMLFormat(filePath)) {
            updateMetadataForOOXML(filePath, applicationName, version, company);
        } else {
            updateMetadataForOLE2(filePath, applicationName, version, company);
        }
    }

    /**
     * Inspects all metadata tags in a DOCX file to check for missing Producer information.
     *
     * @param filePath the path to the DOCX file
     * @return MetadataInspectionResult containing all found metadata
     * @throws IOException if the file cannot be read
     */
    public static MetadataInspectionResult inspectDOCXMetadata(final Path filePath)
            throws IOException {
        MetadataInspectionResult result = new MetadataInspectionResult();

        try (ZipInputStream zis = new ZipInputStream(
                new FileInputStream(filePath.toFile()))) {

            ZipEntry entry;
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setNamespaceAware(true);
            DocumentBuilder builder;
            try {
                builder = factory.newDocumentBuilder();
            } catch (javax.xml.parsers.ParserConfigurationException e) {
                throw new IOException("Failed to create XML parser: " + e.getMessage(), e);
            }

            while ((entry = zis.getNextEntry()) != null) {
                String entryName = entry.getName();

                // Focus on metadata files
                if (entryName.startsWith("docProps/") && entryName.endsWith(".xml")) {
                    result.getAllMetadataFiles().add(entryName);

                    // Read XML content
                    byte[] buffer = new byte[ZIP_BUFFER_SIZE];
                    ByteArrayOutputStream baos = new ByteArrayOutputStream();
                    int len;
                    while ((len = zis.read(buffer)) > 0) {
                        baos.write(buffer, 0, len);
                    }

                    try {
                        Document doc = builder.parse(
                                new ByteArrayInputStream(baos.toByteArray()));
                        Map<String, String> properties = extractAllProperties(doc);
                        result.getAllProperties().put(entryName, properties);

                        // Specifically check app.xml (Extended Properties)
                        if (entryName.equals("docProps/app.xml")) {
                            result.setAppProperties(properties);

                            // Check for Application (Producer equivalent)
                            String application = properties.get("Application");
                            result.setApplicationValue(application);
                            result.setHasApplication(application != null
                                    && !application.isEmpty());

                            // Check for AppVersion
                            String appVersion = properties.get("AppVersion");
                            if (appVersion != null) {
                                result.getAppProperties().put("AppVersion", appVersion);
                            }

                            // Check for Company
                            String company = properties.get("Company");
                            if (company != null) {
                                result.getAppProperties().put("Company", company);
                            }
                        }

                        // Check core.xml (Core Properties)
                        if (entryName.equals("docProps/core.xml")) {
                            result.setCoreProperties(properties);
                        }

                        // Check for Producer in any namespace
                        for (Map.Entry<String, String> prop : properties.entrySet()) {
                            String key = prop.getKey().toLowerCase();
                            if (key.contains("producer") || key.contains("creator")) {
                                result.setHasProducer(true);
                                if (result.getProducerValue() == null) {
                                    result.setProducerValue(prop.getValue());
                                }
                            }
                        }

                    } catch (Exception e) {
                        // Skip files that can't be parsed
                        Map<String, String> errorMap = new HashMap<>();
                        errorMap.put("error", "Failed to parse: " + e.getMessage());
                        result.getAllProperties().put(entryName, errorMap);
                    }

                    zis.closeEntry();
                }
            }
        }

        return result;
    }

    /**
     * Extracts all properties from an XML document.
     *
     * @param doc the XML document
     * @return Map of property names to values
     */
    private static Map<String, String> extractAllProperties(final Document doc) {
        Map<String, String> properties = new HashMap<>();

        // Get root element
        Element root = doc.getDocumentElement();
        if (root == null) {
            return properties;
        }

        // Extract all text nodes and their parent element names
        extractPropertiesRecursive(root, properties, "");

        return properties;
    }

    /**
     * Recursively extracts properties from XML elements.
     *
     * @param element the XML element
     * @param properties the map to store properties
     * @param prefix the namespace prefix
     */
    private static void extractPropertiesRecursive(final Element element,
                                                   final Map<String, String> properties,
                                                   final String prefix) {
        String localName = element.getLocalName();
        if (localName == null) {
            localName = element.getTagName();
        }

        // Get text content
        String textContent = element.getTextContent();
        if (textContent != null && !textContent.trim().isEmpty()) {
            String key = prefix.isEmpty() ? localName : prefix + ":" + localName;
            // Don't overwrite existing values, prefer more specific paths
            if (!properties.containsKey(key)) {
                properties.put(key, textContent.trim());
            }
        }

        // Process child elements
        NodeList children = element.getChildNodes();
        for (int i = 0; i < children.getLength(); i++) {
            Node node = children.item(i);
            if (node.getNodeType() == Node.ELEMENT_NODE) {
                Element childElement = (Element) node;
                String childPrefix = childElement.getPrefix();
                extractPropertiesRecursive(childElement, properties,
                        childPrefix != null ? childPrefix : prefix);
            }
        }
    }
}

