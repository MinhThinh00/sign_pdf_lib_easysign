package vn.easysign.pdf.utils;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.text.TextPosition;

public class PdfTextFinder extends PDFTextStripper {

    private final String searchText;
    private final List<TextLocation> foundLocations = new ArrayList<>();
    private StringBuilder currentLine = new StringBuilder();
    private List<TextPosition> linePositions = new ArrayList<>();

    public PdfTextFinder(String searchText) throws IOException {
        super();
        this.searchText = searchText;
    }

    public List<TextLocation> findText(PDDocument document) throws IOException {
        this.foundLocations.clear();
        this.setSortByPosition(true);
        this.setStartPage(1);
        this.setEndPage(document.getNumberOfPages());
        this.getText(document);
        return foundLocations;
    }

    @Override
    protected void writeString(String string, List<TextPosition> textPositions) throws IOException {
        for (TextPosition text : textPositions) {
            String c = text.getUnicode();
            if (c != null) {
                // Chuẩn hoá unicode để đồng nhất (VD: ă ắ ằ -> NFC)
                c = java.text.Normalizer.normalize(c, java.text.Normalizer.Form.NFC);
                for (int i = 0; i < c.length(); i++) {
                    currentLine.append(c.charAt(i));
                    linePositions.add(text);
                }
            }
        }
    }

    @Override
    protected void writeWordSeparator() throws IOException {
        currentLine.append(getWordSeparator());
        if (!linePositions.isEmpty()) {
            linePositions.add(linePositions.get(linePositions.size() - 1));
        }
    }

    @Override
    protected void writeLineSeparator() throws IOException {
        String lineStr = currentLine.toString();
        // Ignore case for searching
        String lowerLine = lineStr.toLowerCase();
        String lowerSearch = java.text.Normalizer.normalize(searchText, java.text.Normalizer.Form.NFC).toLowerCase();

        int startIndex = 0;
        int index;

        while ((index = lowerLine.indexOf(lowerSearch, startIndex)) != -1) {
            TextPosition startPos = linePositions.get(index);
            TextPosition endPos = linePositions.get(index + lowerSearch.length() - 1);

            TextLocation loc = new TextLocation();
            loc.setPageNumber(this.getCurrentPageNo());
            loc.setX1((int) startPos.getX());
            loc.setY1((int) startPos.getY());
            loc.setX2((int) endPos.getEndX());
            loc.setY2((int) endPos.getY());
            loc.setHeight((int) startPos.getHeight());
            loc.setPageWidth((int) startPos.getPageWidth());
            loc.setPageHeight((int) startPos.getPageHeight());

            foundLocations.add(loc);

            startIndex = index + lowerSearch.length();
        }

        currentLine.setLength(0);
        linePositions.clear();
        super.writeLineSeparator();
    }

    public static class TextLocation {

        private int x1;
        private int y1;
        private int x2;
        private int y2;
        private int height;
        private int pageWidth;
        private int pageHeight;
        private int pageNumber;

        public int getX1() {
            return x1;
        }

        public void setX1(int x1) {
            this.x1 = x1;
        }

        public int getY1() {
            return y1;
        }

        public void setY1(int y1) {
            this.y1 = y1;
        }

        public int getX2() {
            return x2;
        }

        public void setX2(int x2) {
            this.x2 = x2;
        }

        public int getY2() {
            return y2;
        }

        public void setY2(int y2) {
            this.y2 = y2;
        }

        public int getHeight() {
            return height;
        }

        public void setHeight(int height) {
            this.height = height;
        }

        public int getPageWidth() {
            return pageWidth;
        }

        public void setPageWidth(int pageWidth) {
            this.pageWidth = pageWidth;
        }

        public int getPageHeight() {
            return pageHeight;
        }

        public void setPageHeight(int pageHeight) {
            this.pageHeight = pageHeight;
        }

        public int getPageNumber() {
            return pageNumber;
        }

        public void setPageNumber(int pageNumber) {
            this.pageNumber = pageNumber;
        }
    }
}
