package vn.easysign.pdf.graphics;

import java.io.ByteArrayInputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.graphics.image.PDImageXObject;
import org.apache.pdfbox.pdmodel.interactive.digitalsignature.SignatureOptions;
import org.apache.pdfbox.pdmodel.interactive.digitalsignature.visible.PDVisibleSigProperties;
import org.apache.pdfbox.pdmodel.interactive.digitalsignature.visible.PDVisibleSignDesigner;
import vn.easysign.pdf.api.PdfSignOptions;
import vn.easysign.pdf.utils.PdfTextFinder;

public class SignatureAppearanceBuilder {

    public static void buildAppearance(PDDocument document, SignatureOptions signatureOptions, PdfSignOptions options, String sigName, int reservedSize) throws Exception {
        if (options == null || !options.isVisible() || options.getImageBytes() == null) {
            return;
        }

        List<PdfSignOptions> finalLocations = new ArrayList<>();

        if (options.getSearchText() != null && !options.getSearchText().isEmpty()) {
            PdfTextFinder finder = new PdfTextFinder(options.getSearchText());
            List<PdfTextFinder.TextLocation> foundText = finder.findText(document);

            if (foundText.isEmpty()) {
                throw new RuntimeException("Không tìm thấy chuỗi văn bản: " + options.getSearchText());
            }

            if (!options.isMultiSign()) {
                int targetPage = (options.getOrderPage() == 1) ? foundText.get(0).getPageNumber() : foundText.get(foundText.size() - 1).getPageNumber();
                List<PdfTextFinder.TextLocation> pageMatches = foundText.stream().filter(l -> l.getPageNumber() == targetPage).collect(Collectors.toList());

                PdfTextFinder.TextLocation targetLoc = (options.getOrderPosition() == 1) ? pageMatches.get(0) : pageMatches.get(pageMatches.size() - 1);

                foundText.clear();
                foundText.add(targetLoc);
            }

            // Đổi TextLocation thành PdfSignOptions để tiện xử lý chung
            for (PdfTextFinder.TextLocation loc : foundText) {
                PdfSignOptions opt = cloneOptions(options);
                opt.setPageNumber(loc.getPageNumber());

                int targetX = 0, targetY = 0;
                int distance = options.getDistanceFormatPosition();
                int horizontalDistance = options.getHorizontalDistance();
                int imgWidth = (int) options.getVisibleWidth();
                int imgHeight = (int) options.getVisibleHeight();

                if ("TOP".equalsIgnoreCase(options.getSearchPosition())) {
                    targetX = loc.getX1();
                    targetY = loc.getPageHeight() - loc.getY1() + loc.getHeight() + distance + 5;
                } else if ("BOTTOM".equalsIgnoreCase(options.getSearchPosition())) {
                    targetX = loc.getX1() + horizontalDistance;
                    targetY = loc.getPageHeight() - loc.getY1() - loc.getHeight() - imgHeight - distance;
                } else if ("LEFT".equalsIgnoreCase(options.getSearchPosition())) {
                    targetX = loc.getX1() - imgWidth - distance;
                    targetY = loc.getPageHeight() - loc.getY1() - imgHeight;
                } else if ("RIGHT".equalsIgnoreCase(options.getSearchPosition())) {
                    targetX = loc.getX2() + distance;
                    targetY = loc.getPageHeight() - loc.getY1() - imgHeight;
                } else if ("CENTER".equalsIgnoreCase(options.getSearchPosition())) {
                    targetX = Math.round(loc.getX1() - (imgWidth / 3.0f));
                    targetY = loc.getPageHeight() - loc.getY1() - (imgHeight / 2) - distance;
                }

                opt.setVisibleX(targetX);
                opt.setVisibleY(targetY);
                finalLocations.add(opt);
            }
        } else if (options.getMultipleLocations() != null && !options.getMultipleLocations().isEmpty()) {
            finalLocations.addAll(options.getMultipleLocations());
        } else {
            finalLocations.add(options);
        }

        PDImageXObject image = PDImageXObject.createFromByteArray(document, options.getImageBytes(), "signature");

        for (int i = 0; i < finalLocations.size(); i++) {
            PdfSignOptions locOpt = finalLocations.get(i);
            int zeroBasedPage = locOpt.getPageNumber() - 1;

            // Vị trí đầu tiên: Tạo Digital Signature Field chuẩn xác
            if (i == 0) {
                options.setPageNumber(locOpt.getPageNumber()); // Update back to main options just in case

                // Trong PDFBox 2.x, PDVisibleSignDesigner và PDVisibleSigProperties yêu cầu 1-based page index
                PDVisibleSignDesigner visibleSignDesigner = new PDVisibleSignDesigner(document, new ByteArrayInputStream(options.getImageBytes()), locOpt.getPageNumber());

                // PDVisibleSignDesigner yêu cầu toạ độ Y tính từ Top-Left
                float pageHeight = document.getPage(zeroBasedPage).getMediaBox().getHeight();
                float topLeftY = pageHeight - locOpt.getVisibleY() - locOpt.getVisibleHeight();

                visibleSignDesigner.xAxis(locOpt.getVisibleX()).yAxis(topLeftY).width(locOpt.getVisibleWidth()).height(locOpt.getVisibleHeight()).signatureFieldName(sigName);

                PDVisibleSigProperties visibleSignatureProperties = new PDVisibleSigProperties();
                visibleSignatureProperties
                    .signerName("Signer")
                    .signerLocation("Vietnam")
                    .signatureReason("Security signature")
                    .preferredSize(reservedSize)
                    .page(locOpt.getPageNumber()) // 1-based
                    .visualSignEnabled(true)
                    .setPdVisibleSignature(visibleSignDesigner)
                    .buildSignature();

                signatureOptions.setVisualSignature(visibleSignatureProperties.getVisibleSignature());
                // Nhưng SignatureOptions.setPage lại yêu cầu 0-based page index
                signatureOptions.setPage(zeroBasedPage);
            }

            if (i > 0) {
                try (PDPageContentStream contentStream = new PDPageContentStream(document, document.getPage(zeroBasedPage), PDPageContentStream.AppendMode.APPEND, true, true)) {
                    contentStream.drawImage(image, locOpt.getVisibleX(), locOpt.getVisibleY(), locOpt.getVisibleWidth(), locOpt.getVisibleHeight());
                }
            }
        }
    }

    private static PdfSignOptions cloneOptions(PdfSignOptions src) {
        PdfSignOptions clone = new PdfSignOptions();
        clone.setVisibleWidth(src.getVisibleWidth());
        clone.setVisibleHeight(src.getVisibleHeight());
        return clone;
    }
}
