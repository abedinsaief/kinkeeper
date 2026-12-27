package app.kinkeeper;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Writes an editable .docx without any external library. Photos must be JPEG. */
public class DocxWriter {
    public interface Sizer { int[] size(File f) throws IOException; }

    private static final String HEAD = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>";
    private static final String REL = "http://schemas.openxmlformats.org/officeDocument/2006/relationships";

    public static void write(OutputStream out, String title, List<Entry> people, Sizer sizer) throws IOException {
        try (ZipOutputStream zip = new ZipOutputStream(out)) {
            StringBuilder body = new StringBuilder(para(title, 40, true));
            StringBuilder rels = new StringBuilder();
            int image = 0;
            for (Entry e : people) {
                body.append(para(e.name, 30, true));
                for (String line : e.lines) body.append(para(line, 22, false));
                for (File f : e.photos) {
                    image++;
                    int[] s = sizer.size(f);
                    // Fit inside 3 x 3 inches (914400 EMU per inch).
                    double scale = 2743200.0 / Math.max(s[0], s[1]);
                    body.append(picture(image, (long) (s[0] * scale), (long) (s[1] * scale)));
                    rels.append("<Relationship Id=\"img").append(image).append("\" Type=\"").append(REL)
                        .append("/image\" Target=\"media/").append(image).append(".jpg\"/>");
                    zip.putNextEntry(new ZipEntry("word/media/" + image + ".jpg"));
                    Files.copy(f.toPath(), zip);
                    zip.closeEntry();
                }
            }
            put(zip, "[Content_Types].xml", HEAD
                + "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">"
                + "<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>"
                + "<Default Extension=\"xml\" ContentType=\"application/xml\"/>"
                + "<Default Extension=\"jpg\" ContentType=\"image/jpeg\"/>"
                + "<Override PartName=\"/word/document.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml\"/>"
                + "</Types>");
            put(zip, "_rels/.rels", HEAD
                + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">"
                + "<Relationship Id=\"doc\" Type=\"" + REL + "/officeDocument\" Target=\"word/document.xml\"/></Relationships>");
            put(zip, "word/_rels/document.xml.rels", HEAD
                + "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" + rels + "</Relationships>");
            put(zip, "word/document.xml", HEAD
                + "<w:document xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\""
                + " xmlns:r=\"" + REL + "\""
                + " xmlns:wp=\"http://schemas.openxmlformats.org/drawingml/2006/wordprocessingDrawing\""
                + " xmlns:a=\"http://schemas.openxmlformats.org/drawingml/2006/main\""
                + " xmlns:pic=\"http://schemas.openxmlformats.org/drawingml/2006/picture\"><w:body>" + body
                + "<w:sectPr><w:pgSz w:w=\"11906\" w:h=\"16838\"/>"
                + "<w:pgMar w:top=\"1134\" w:right=\"1134\" w:bottom=\"1134\" w:left=\"1134\"/></w:sectPr></w:body></w:document>");
        }
    }

    private static void put(ZipOutputStream zip, String name, String text) throws IOException {
        zip.putNextEntry(new ZipEntry(name));
        zip.write(text.getBytes(StandardCharsets.UTF_8));
        zip.closeEntry();
    }

    private static String para(String text, int halfPoints, boolean bold) {
        String[] parts = text.split("\n", -1);
        StringBuilder run = new StringBuilder();
        for (int i = 0; i < parts.length; i++) {
            if (i > 0) run.append("<w:br/>");
            run.append("<w:t xml:space=\"preserve\">").append(escape(parts[i])).append("</w:t>");
        }
        return "<w:p><w:r><w:rPr>" + (bold ? "<w:b/>" : "") + "<w:sz w:val=\"" + halfPoints + "\"/></w:rPr>"
            + run + "</w:r></w:p>";
    }

    static String escape(String s) {
        return s.replaceAll("[\\x00-\\x08\\x0B\\x0C\\x0E-\\x1F]", "")
            .replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }

    private static String picture(int id, long cx, long cy) {
        return "<w:p><w:r><w:drawing><wp:inline><wp:extent cx=\"" + cx + "\" cy=\"" + cy + "\"/>"
            + "<wp:docPr id=\"" + id + "\" name=\"Photo " + id + "\"/>"
            + "<a:graphic><a:graphicData uri=\"http://schemas.openxmlformats.org/drawingml/2006/picture\">"
            + "<pic:pic><pic:nvPicPr><pic:cNvPr id=\"" + id + "\" name=\"" + id + ".jpg\"/><pic:cNvPicPr/></pic:nvPicPr>"
            + "<pic:blipFill><a:blip r:embed=\"img" + id + "\"/><a:stretch><a:fillRect/></a:stretch></pic:blipFill>"
            + "<pic:spPr><a:xfrm><a:off x=\"0\" y=\"0\"/><a:ext cx=\"" + cx + "\" cy=\"" + cy + "\"/></a:xfrm>"
            + "<a:prstGeom prst=\"rect\"><a:avLst/></a:prstGeom></pic:spPr></pic:pic>"
            + "</a:graphicData></a:graphic></wp:inline></w:drawing></w:r></w:p>";
    }
}
