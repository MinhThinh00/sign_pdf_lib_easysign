package vn.easysign.pdf.api;

import vn.easysign.pdf.core.PdfBoxSignLib;
import java.io.InputStream;
import java.io.OutputStream;
import java.security.cert.Certificate;
import java.util.Base64;

public class EasyPdfSigner {
    
    /**
     * BƯỚC 1: Tạo file tạm và tính Hash của dữ liệu cần ký.
     * Hỗ trợ ký nhiều lần (append mode) nếu file đã có chữ ký.
     */
    public PdfSignData createHash(InputStream pdfInputStream, String hashAlgorithm, Certificate[] chain, TSAClient tsaClient, PdfSignOptions options) throws Exception {
        PdfBoxSignLib signer = new PdfBoxSignLib();
        return signer.createHash(pdfInputStream, hashAlgorithm, chain, tsaClient, options);
    }
    
    /**
     * BƯỚC 3: Nhận chữ ký (Raw RSA Signature base64) từ HSM, bọc thành PKCS#7 CMS và nhét vào file PDF tạm.
     */
    public void insertSignature(PdfSignData signData, String base64Signature, Certificate[] chain, String hashAlgorithm, OutputStream finalOutput, TSAClient tsaClient) throws Exception {
        byte[] rawSignature = Base64.getDecoder().decode(base64Signature);
        PdfBoxSignLib signer = new PdfBoxSignLib();
        signer.insertSignature(signData, rawSignature, chain, hashAlgorithm, finalOutput, tsaClient);
    }
}
