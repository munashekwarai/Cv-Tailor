package com.example.cvtailor.util;

import org.apache.poi.xwpf.usermodel.*;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.List;

public class DocxUtils {

    public static String docxToHtml(File docxFile) throws Exception {
        try (FileInputStream fis = new FileInputStream(docxFile)) {
            XWPFDocument doc = new XWPFDocument(fis);
            StringBuilder html = new StringBuilder();
            html.append("<body>");
            List<IBodyElement> elements = doc.getBodyElements();
            for (IBodyElement el : elements) {
                if (el instanceof XWPFParagraph) {
                    XWPFParagraph p = (XWPFParagraph) el;
                    String text = p.getText();
                    if (text == null || text.trim().isEmpty()) continue;
                    String style = p.getStyle();
                    if (style != null && style.toLowerCase().contains("heading")) {
                        html.append("<h3>").append(escape(text)).append("</h3>");
                    } else if (p.getNumID() != null) {
                        html.append("<ul><li>").append(escape(text)).append("</li></ul>");
                    } else {
                        html.append("<p>").append(escape(text)).append("</p>");
                    }
                } else if (el instanceof XWPFTable) {
                    XWPFTable tbl = (XWPFTable) el;
                    html.append("<div class='table'>");
                    for (XWPFTableRow row : tbl.getRows()) {
                        for (XWPFTableCell cell : row.getTableCells()) {
                            html.append("<p>").append(escape(cell.getText())).append("</p>");
                        }
                    }
                    html.append("</div>");
                }
            }
            html.append("</body>");
            return html.toString();
        }
    }

    public static void createDocxFromSections(java.util.Map<String, java.util.List<String>> sections, File outFile) throws Exception {
        XWPFDocument doc = new XWPFDocument();
        for (java.util.Map.Entry<String, java.util.List<String>> e : sections.entrySet()) {
            String title = e.getKey();
            if (title != null && !title.equals("top")) {
                XWPFParagraph h = doc.createParagraph();
                h.setStyle("Heading2");
                XWPFRun r = h.createRun();
                r.setText(title);
            }
            for (String line : e.getValue()) {
                if (line.length() > 200 || line.contains("\n")) {
                    XWPFParagraph p = doc.createParagraph();
                    p.createRun().setText(line);
                } else {
                    XWPFParagraph li = doc.createParagraph();
                    li.setStyle("ListBullet");
                    li.createRun().setText(line);
                }
            }
        }
        try (FileOutputStream fos = new FileOutputStream(outFile)) {
            doc.write(fos);
        }
    }

    private static String escape(String s) {
        return s.replaceAll("&", "&amp;").replaceAll("<", "&lt;").replaceAll(">", "&gt;");
    }
}
