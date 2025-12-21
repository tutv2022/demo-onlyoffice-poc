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

import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/**
 * Utility class to generate minimal valid Office document templates.
 */
public final class TemplateFileGenerator {

    /**
     * Private constructor to prevent instantiation.
     */
    private TemplateFileGenerator() {
        // Utility class
    }

    /**
     * Generate minimal valid Office document templates.
     * @param baseDir base directory for templates
     */
    public static void generateTemplates(final String baseDir) {
        String[] extensions = {"docx", "xlsx", "pptx"};
        String[] types = {"new", "sample"};

        for (String type : types) {
            for (String ext : extensions) {
                String fileName = (type.equals("sample") ? "sample." : "new.")
                        + ext;
                Path templatePath = Paths.get(baseDir, "document-templates",
                        type, fileName);
                try {
                    Files.createDirectories(templatePath.getParent());
                    if (!Files.exists(templatePath)) {
                        createMinimalOfficeDocument(templatePath, ext);
                    }
                } catch (IOException e) {
                    System.err.println("Failed to create template: "
                            + templatePath + " - "
                            + e.getMessage());
                }
            }
        }
    }

    /**
     * Create a minimal valid Office document.
     * @param filePath path to create the file
     * @param extension file extension (docx, xlsx, pptx)
     */
    private static void createMinimalOfficeDocument(final Path filePath,
                                                    final String extension)
            throws IOException {
        try (ZipOutputStream zos = new ZipOutputStream(
                new FileOutputStream(filePath.toFile()))) {
            // Create [Content_Types].xml
            ZipEntry contentTypes = new ZipEntry("[Content_Types].xml");
            zos.putNextEntry(contentTypes);
            String contentTypesXml = getContentTypesXml(extension);
            zos.write(contentTypesXml.getBytes());
            zos.closeEntry();

            // Create _rels/.rels
            ZipEntry rels = new ZipEntry("_rels/.rels");
            zos.putNextEntry(rels);
            String relsXml = getRelsXml(extension);
            zos.write(relsXml.getBytes());
            zos.closeEntry();

            // Create main document part
            String mainPartPath = getMainPartPath(extension);
            ZipEntry mainPart = new ZipEntry(mainPartPath);
            zos.putNextEntry(mainPart);
            String mainPartXml = getMainPartXml(extension);
            zos.write(mainPartXml.getBytes());
            zos.closeEntry();

            // For Excel files, create additional required files
            if ("xlsx".equals(extension)) {
                // Create xl/_rels/workbook.xml.rels
                ZipEntry workbookRels = new ZipEntry("xl/_rels/workbook.xml.rels");
                zos.putNextEntry(workbookRels);
                String workbookRelsXml = getWorkbookRelsXml();
                zos.write(workbookRelsXml.getBytes());
                zos.closeEntry();

                // Create xl/worksheets/sheet1.xml
                ZipEntry sheet1 = new ZipEntry("xl/worksheets/sheet1.xml");
                zos.putNextEntry(sheet1);
                String sheet1Xml = getSheet1Xml();
                zos.write(sheet1Xml.getBytes());
                zos.closeEntry();
            }
        }
    }

    private static String getContentTypesXml(final String extension) {
        if ("docx".equals(extension)) {
            return "<?xml version=\"1.0\" encoding=\"UTF-8\" "
                    + "standalone=\"yes\"?>"
                    + "<Types xmlns=\"http://schemas.openxmlformats.org/"
                    + "package/2006/content-types\">"
                    + "<Default Extension=\"rels\" "
                    + "ContentType=\"application/"
                    + "vnd.openxmlformats-package.relationships+xml\"/>"
                    + "<Default Extension=\"xml\" "
                    + "ContentType=\"application/xml\"/>"
                    + "<Override PartName=\"/word/document.xml\" "
                    + "ContentType=\"application/vnd.openxmlformats-"
                    + "officedocument.wordprocessingml.document.main+xml\"/>"
                    + "</Types>";
        } else if ("xlsx".equals(extension)) {
            return "<?xml version=\"1.0\" encoding=\"UTF-8\" "
                    + "standalone=\"yes\"?>"
                    + "<Types xmlns=\"http://schemas.openxmlformats.org/"
                    + "package/2006/content-types\">"
                    + "<Default Extension=\"rels\" "
                    + "ContentType=\"application/"
                    + "vnd.openxmlformats-package.relationships+xml\"/>"
                    + "<Default Extension=\"xml\" "
                    + "ContentType=\"application/xml\"/>"
                    + "<Override PartName=\"/xl/workbook.xml\" "
                    + "ContentType=\"application/vnd.openxmlformats-"
                    + "officedocument.spreadsheetml.sheet.main+xml\"/>"
                    + "<Override PartName=\"/xl/worksheets/sheet1.xml\" "
                    + "ContentType=\"application/vnd.openxmlformats-"
                    + "officedocument.spreadsheetml.worksheet+xml\"/>"
                    + "</Types>";
        } else { // pptx
            return "<?xml version=\"1.0\" encoding=\"UTF-8\" "
                    + "standalone=\"yes\"?>"
                    + "<Types xmlns=\"http://schemas.openxmlformats.org/"
                    + "package/2006/content-types\">"
                    + "<Default Extension=\"rels\" "
                    + "ContentType=\"application/"
                    + "vnd.openxmlformats-package.relationships+xml\"/>"
                    + "<Default Extension=\"xml\" "
                    + "ContentType=\"application/xml\"/>"
                    + "<Override PartName=\"/ppt/presentation.xml\" "
                    + "ContentType=\"application/vnd.openxmlformats-"
                    + "officedocument.presentationml.presentation.main+xml\"/>"
                    + "</Types>";
        }
    }

    private static String getRelsXml(final String extension) {
        if ("docx".equals(extension)) {
            return "<?xml version=\"1.0\" encoding=\"UTF-8\" "
                    + "standalone=\"yes\"?>"
                    + "<Relationships xmlns=\"http://schemas."
                    + "openxmlformats.org/package/2006/relationships\">"
                    + "<Relationship Id=\"rId1\" Type=\"http://schemas."
                    + "openxmlformats.org/officeDocument/2006/"
                    + "relationships/officeDocument\" "
                    + "Target=\"word/document.xml\"/>"
                    + "</Relationships>";
        } else if ("xlsx".equals(extension)) {
            return "<?xml version=\"1.0\" encoding=\"UTF-8\" "
                    + "standalone=\"yes\"?>"
                    + "<Relationships xmlns=\"http://schemas."
                    + "openxmlformats.org/package/2006/relationships\">"
                    + "<Relationship Id=\"rId1\" Type=\"http://schemas."
                    + "openxmlformats.org/officeDocument/2006/"
                    + "relationships/officeDocument\" "
                    + "Target=\"xl/workbook.xml\"/>"
                    + "</Relationships>";
        } else { // pptx
            return "<?xml version=\"1.0\" encoding=\"UTF-8\" "
                    + "standalone=\"yes\"?>"
                    + "<Relationships xmlns=\"http://schemas."
                    + "openxmlformats.org/package/2006/relationships\">"
                    + "<Relationship Id=\"rId1\" Type=\"http://schemas."
                    + "openxmlformats.org/officeDocument/2006/"
                    + "relationships/officeDocument\" "
                    + "Target=\"ppt/presentation.xml\"/>"
                    + "</Relationships>";
        }
    }

    private static String getMainPartPath(final String extension) {
        if ("docx".equals(extension)) {
            return "word/document.xml";
        } else if ("xlsx".equals(extension)) {
            return "xl/workbook.xml";
        } else { // pptx
            return "ppt/presentation.xml";
        }
    }

    private static String getMainPartXml(final String extension) {
        if ("docx".equals(extension)) {
            return "<?xml version=\"1.0\" encoding=\"UTF-8\" "
                    + "standalone=\"yes\"?>"
                    + "<w:document xmlns:w=\"http://schemas."
                    + "openxmlformats.org/wordprocessingml/2006/main\">"
                    + "<w:body><w:p><w:r><w:t></w:t></w:r></w:p></w:body>"
                    + "</w:document>";
        } else if ("xlsx".equals(extension)) {
            return "<?xml version=\"1.0\" encoding=\"UTF-8\" "
                    + "standalone=\"yes\"?>"
                    + "<workbook xmlns=\"http://schemas."
                    + "openxmlformats.org/spreadsheetml/2006/main\" "
                    + "xmlns:r=\"http://schemas.openxmlformats.org/"
                    + "officeDocument/2006/relationships\">"
                    + "<sheets><sheet name=\"Sheet1\" sheetId=\"1\" "
                    + "r:id=\"rId1\"/></sheets></workbook>";
        } else { // pptx
            return "<?xml version=\"1.0\" encoding=\"UTF-8\" "
                    + "standalone=\"yes\"?>"
                    + "<p:presentation xmlns:p=\"http://schemas."
                    + "openxmlformats.org/presentationml/2006/main\" "
                    + "xmlns:r=\"http://schemas.openxmlformats.org/"
                    + "officeDocument/2006/relationships\">"
                    + "<p:sldMasterIdLst/><p:sldIdLst/></p:presentation>";
        }
    }

    /**
     * Get workbook relationships XML for Excel files.
     * @return workbook relationships XML
     */
    private static String getWorkbookRelsXml() {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\" "
                + "standalone=\"yes\"?>"
                + "<Relationships xmlns=\"http://schemas."
                + "openxmlformats.org/package/2006/relationships\">"
                + "<Relationship Id=\"rId1\" Type=\"http://schemas."
                + "openxmlformats.org/officeDocument/2006/relationships/"
                + "worksheet\" Target=\"worksheets/sheet1.xml\"/>"
                + "</Relationships>";
    }

    /**
     * Get sheet1.xml content for Excel files.
     * @return sheet1.xml content
     */
    private static String getSheet1Xml() {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\" "
                + "standalone=\"yes\"?>"
                + "<worksheet xmlns=\"http://schemas."
                + "openxmlformats.org/spreadsheetml/2006/main\">"
                + "<sheetData/>"
                + "</worksheet>";
    }
}

