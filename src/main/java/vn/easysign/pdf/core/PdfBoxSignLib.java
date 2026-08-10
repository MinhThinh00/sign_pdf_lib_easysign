package vn.easysign.pdf.core;

import org.apache.pdfbox.io.IOUtils;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.interactive.digitalsignature.ExternalSigningSupport;
import org.apache.pdfbox.pdmodel.interactive.digitalsignature.PDSignature;
import org.apache.pdfbox.pdmodel.interactive.digitalsignature.SignatureOptions;
import vn.easysign.pdf.api.PdfSignData;
import vn.easysign.pdf.api.PdfSignOptions;
import vn.easysign.pdf.api.TSAClient;
import vn.easysign.pdf.crypto.CmsSignatureBuilder;
import vn.easysign.pdf.graphics.SignatureAppearanceBuilder;

import java.io.InputStream;
import java.io.OutputStream;
import java.security.cert.Certificate;
import java.util.Calendar;
import java.util.Date;
import java.util.UUID;

public class PdfBoxSignLib {
    
    public PdfSignData createHash(InputStream pdfInputStream, String hashAlg, Certificate[] chain, TSAClient tsaClient, PdfSignOptions options) throws Exception {
        byte[] inputBytes = IOUtils.toByteArray(pdfInputStream);
        
        try (PDDocument document = PDDocument.load(inputBytes)) {
            
            
             
            PDSignature signature = new PDSignature();
            signature.setFilter(PDSignature.FILTER_ADOBE_PPKLITE);
            signature.setSubFilter(org.apache.pdfbox.cos.COSName.getPDFName("ETSI.CAdES.detached"));
            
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
            
            SignatureAppearanceBuilder.buildAppearance(document, signatureOptions, options, sigName, reservedSize);

            document.addSignature(signature, signatureOptions);

            java.io.File tempFile = java.io.File.createTempFile("easysign_tmp_", ".pdf");
            
            try (java.io.FileOutputStream tempOut = new java.io.FileOutputStream(tempFile)) {
                ExternalSigningSupport externalSigning = document.saveIncrementalForExternalSigning(tempOut);
                
                byte[] documentBytes = IOUtils.toByteArray(externalSigning.getContent());
                java.security.MessageDigest md = java.security.MessageDigest.getInstance(hashAlg);
                byte[] documentHash = md.digest(documentBytes);

                byte[] hashToSign = CmsSignatureBuilder.getAuthenticatedAttributesHash(documentHash, chain, hashAlg, signDate);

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
            injectedSignature[i] = '0';
        }
        injectedSignature[gapSize - 1] = '>';

        try (java.io.FileInputStream tempIn = new java.io.FileInputStream(tempFile)) {
            byte[] tempBytes = IOUtils.toByteArray(tempIn);
            finalOut.write(tempBytes, 0, gapStart);
            finalOut.write(injectedSignature);
            finalOut.write(tempBytes, gapEnd, tempBytes.length - gapEnd);
        } finally {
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
