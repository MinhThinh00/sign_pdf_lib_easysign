package vn.easysign.pdf.core;

import org.apache.pdfbox.pdmodel.interactive.digitalsignature.SignatureInterface;
import vn.easysign.pdf.crypto.CmsSignatureBuilder;

import java.io.InputStream;
import java.security.PrivateKey;
import java.security.cert.Certificate;

public class PdfBoxExternalSignature implements SignatureInterface {
    private PrivateKey privateKey;
    private Certificate[] certificateChain;
    private String hashAlgorithm;

    public PdfBoxExternalSignature(PrivateKey privateKey, Certificate[] certificateChain, String hashAlgorithm) {
        this.privateKey = privateKey;
        this.certificateChain = certificateChain;
        this.hashAlgorithm = hashAlgorithm;
    }

    @Override
    public byte[] sign(InputStream content) {
        try {
            // Chuyển giao toàn bộ dữ liệu PDF cần băm cho Bouncy Castle xử lý
            return CmsSignatureBuilder.createPKCS7Signature(content, privateKey, certificateChain, hashAlgorithm);
        } catch (Exception e) {
            throw new RuntimeException("Error generating CMS signature", e);
        }
    }
}
