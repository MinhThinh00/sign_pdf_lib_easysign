package vn.easysign.pdf.core;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.interactive.digitalsignature.PDSignature;
import org.apache.pdfbox.pdmodel.interactive.digitalsignature.SignatureOptions;
import org.apache.pdfbox.pdmodel.interactive.digitalsignature.ExternalSigningSupport;
import org.apache.pdfbox.io.IOUtils;
import vn.easysign.pdf.api.PdfSignData;
import vn.easysign.pdf.api.TSAClient;
import vn.easysign.pdf.crypto.CmsSignatureBuilder;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.security.cert.Certificate;
import java.util.Calendar;
import java.util.Date;
import java.util.Base64;
import java.util.UUID;

public class PdfBoxSignLib {
    
    public PdfSignData createHash(InputStream pdfInputStream, String hashAlg, Certificate[] chain, TSAClient tsaClient) throws Exception {
        // Dùng byte array thay vì file để hỗ trợ incremental save tốt nhất khi ký nhiều lần
        byte[] inputBytes = IOUtils.toByteArray(pdfInputStream);
        
        try (PDDocument document = PDDocument.load(inputBytes)) {
             
            PDSignature signature = new PDSignature();
            signature.setFilter(PDSignature.FILTER_ADOBE_PPKLITE);
            signature.setSubFilter(PDSignature.SUBFILTER_ADBE_PKCS7_DETACHED);
            
            // Random tên field để ký nhiều lần không bị trùng
            String sigName = "Signature_" + UUID.randomUUID().toString().substring(0,8);
            signature.setName(sigName); 
            
            Date signDate = new Date();
            Calendar cal = Calendar.getInstance();
            cal.setTime(signDate);
            signature.setSignDate(cal);

            SignatureOptions signatureOptions = new SignatureOptions();
            int reservedSize = 8192;
            if (tsaClient != null) {
                reservedSize += tsaClient.getTokenSizeEstimate();
            }
            signatureOptions.setPreferredSignatureSize(reservedSize * 2);
            document.addSignature(signature, signatureOptions);

            // Ghi ra file tạm trên ổ cứng (chống tràn RAM khi file PDF dung lượng lớn)
            java.io.File tempFile = java.io.File.createTempFile("easysign_tmp_", ".pdf");
            
            try (java.io.FileOutputStream tempOut = new java.io.FileOutputStream(tempFile)) {
                ExternalSigningSupport externalSigning = document.saveIncrementalForExternalSigning(tempOut);
                
                // Băm dữ liệu file PDF
                byte[] documentBytes = IOUtils.toByteArray(externalSigning.getContent());
                java.security.MessageDigest md = java.security.MessageDigest.getInstance(hashAlg);
                byte[] documentHash = md.digest(documentBytes);

                // Tạo Hash của Authenticated Attributes để gửi đi HSM
                byte[] hashToSign = CmsSignatureBuilder.getAuthenticatedAttributesHash(documentHash, chain, hashAlg, signDate);

                // BẮT BUỘC: gọi setSignature bằng chữ ký rỗng (dummy) để PDFBox xả toàn bộ dữ liệu ra file tạm trên đĩa.
                // Nếu không gọi, file temp sẽ bị rỗng (0 bytes). Mảng byte khi chuyển sang Hex sẽ tốn length * 2 bytes, vừa khít gap size.
                byte[] dummySig = new byte[reservedSize];
                externalSigning.setSignature(dummySig);

                PdfSignData data = new PdfSignData();
                data.setTempFilePath(tempFile.getAbsolutePath());
                data.setDocumentHash(documentHash);
                data.setHashToSign(hashToSign);
                data.setSignDate(signDate);
                data.setSignatureFieldName(sigName);
                
                return data;
            }
        }
    }

    public void insertSignature(PdfSignData signData, byte[] rawSignature, Certificate[] chain, String hashAlg, OutputStream finalOut, TSAClient tsaClient) throws Exception {
        // Bọc Raw RSA Signature vào khối CMS PKCS#7
        byte[] cmsSignature = CmsSignatureBuilder.buildCMSSignature(signData.getDocumentHash(), rawSignature, chain, hashAlg, signData.getSignDate(), tsaClient);

        int[] byteRange;
        java.io.File tempFile = new java.io.File(signData.getTempFilePath());
        if (!tempFile.exists()) {
            throw new RuntimeException("Không tìm thấy file tạm: " + tempFile.getAbsolutePath());
        }
        
        try (PDDocument doc = PDDocument.load(tempFile)) {
            PDSignature sig = null;
            for (PDSignature s : doc.getSignatureDictionaries()) {
                if (signData.getSignatureFieldName().equals(s.getName())) {
                    sig = s;
                    break;
                }
            }
            if(sig == null) {
                // Thử lấy chữ ký cuối cùng nếu không tìm thấy bằng tên
                if(doc.getSignatureDictionaries().size() > 0) {
                    sig = doc.getSignatureDictionaries().get(doc.getSignatureDictionaries().size() - 1);
                } else {
                    throw new RuntimeException("Không tìm thấy Signature Dictionary trong file tạm");
                }
            }
            byteRange = sig.getByteRange();
        }

        if (byteRange.length != 4) {
            throw new RuntimeException("ByteRange không hợp lệ");
        }

        int gapStart = byteRange[0] + byteRange[1];
        int gapEnd = byteRange[2];
        int gapSize = gapEnd - gapStart;

        String hexCms = bytesToHex(cmsSignature);
        byte[] hexBytes = hexCms.getBytes("UTF-8");
        
        if(hexBytes.length + 2 > gapSize) {
            throw new RuntimeException("Kích thước chữ ký (" + hexBytes.length + ") quá lớn so với khoảng trống (" + gapSize + ")");
        }

        byte[] injectedSignature = new byte[gapSize];
        injectedSignature[0] = '<';
        System.arraycopy(hexBytes, 0, injectedSignature, 1, hexBytes.length);
        for(int i = hexBytes.length + 1; i < gapSize - 1; i++) {
            injectedSignature[i] = '0'; // Padding bằng ký tự 0
        }
        injectedSignature[gapSize - 1] = '>';

        // Đọc bytes từ file tạm và ghi ra finalOut
        try (java.io.FileInputStream tempIn = new java.io.FileInputStream(tempFile)) {
            byte[] tempBytes = IOUtils.toByteArray(tempIn);
            finalOut.write(tempBytes, 0, gapStart);
            finalOut.write(injectedSignature);
            finalOut.write(tempBytes, gapEnd, tempBytes.length - gapEnd);
        } finally {
            // Dùng xong file tạm phải xóa luôn
            signData.cleanup();
        }
    }
    
    private static final char[] HEX_ARRAY = "0123456789ABCDEF".toCharArray();
    public static String bytesToHex(byte[] bytes) {
        char[] hexChars = new char[bytes.length * 2];
        for (int j = 0; j < bytes.length; j++) {
            int v = bytes[j] & 0xFF;
            hexChars[j * 2] = HEX_ARRAY[v >>> 4];
            hexChars[j * 2 + 1] = HEX_ARRAY[v & 0x0F];
        }
        return new String(hexChars);
    }
}
