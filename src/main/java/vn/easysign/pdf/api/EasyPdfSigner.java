package vn.easysign.pdf.api;

import vn.easysign.pdf.core.PdfBoxSignLib;

import java.io.InputStream;
import java.io.OutputStream;
import java.security.PrivateKey;
import java.security.cert.Certificate;

public class EasyPdfSigner {
    
    /**
     * Ký số vô hình vào file PDF
     * @param pdfInputStream Luồng đọc file PDF gốc
     * @param pdfOutputStream Luồng xuất file PDF sau khi ký
     * @param privateKey Khóa bí mật
     * @param certificateChain Chuỗi chứng thư số
     * @param hashAlgorithm Thuật toán băm (VD: SHA-256)
     */
    public void signInvisible(InputStream pdfInputStream, OutputStream pdfOutputStream, PrivateKey privateKey, Certificate[] certificateChain, String hashAlgorithm) throws Exception {
        PdfBoxSignLib coreLib = new PdfBoxSignLib();
        coreLib.signPdfInvisible(pdfInputStream, pdfOutputStream, privateKey, certificateChain, hashAlgorithm);
    }
}
