package vn.easysign.pdf.demo;

import vn.easysign.pdf.core.PdfSignatureInfo;
import vn.easysign.pdf.core.PdfVerifyLib;

import java.io.FileInputStream;
import java.io.InputStream;
import java.security.cert.Certificate;
import java.security.cert.X509Certificate;
import java.text.SimpleDateFormat;
import java.util.List;

public class DemoVerify {
    public static void main(String[] args) {
        String pdfFilePath = "C:\\Users\\admin\\Downloads\\pdf_lib_signed.pdf";
        
        try (InputStream pdfStream = new FileInputStream(pdfFilePath);
             PdfVerifyLib verifyLib = new PdfVerifyLib(pdfStream)) {
            
            System.out.println("====== BẮT ĐẦU XÁC THỰC CHỮ KÝ PDF ======");
            List<String> signatureNames = verifyLib.getSignatureNames();
            System.out.println("Tìm thấy " + signatureNames.size() + " chữ ký trong tài liệu.");
            
            for (String name : signatureNames) {
                System.out.println("\n--- Đang kiểm tra chữ ký: " + name + " ---");
                
                PdfSignatureInfo sigInfo = verifyLib.readSignatureData(name);
                
                boolean isIntegrity = sigInfo.verifySignatureIntegrityAndAuthenticity();
                System.out.println("[+] Tính toàn vẹn (Integrity) và hợp lệ (Authenticity): " + (isIntegrity ? "HỢP LỆ" : "KHÔNG HỢP LỆ"));
                
                boolean coversWholeDocument = verifyLib.signatureCoversWholeDocument(name);
                System.out.println("[+] Bao trùm toàn bộ tài liệu (Covers whole document): " + (coversWholeDocument ? "CÓ" : "KHÔNG"));
                
                int revision = verifyLib.getRevision(name);
                int totalRevisions = verifyLib.getTotalRevisions();
                System.out.println("[+] Phiên bản tài liệu (Revision): " + revision + " / " + totalRevisions);
                
                SimpleDateFormat sdf = new SimpleDateFormat("HH:mm:ss dd/MM/yyyy");
                String signTime = sdf.format(sigInfo.getSignDate().getTime());
                System.out.println("[+] Thời gian ký: " + signTime);
                
                Certificate[] certs = sigInfo.getSignCertificateChain();
                System.out.println("[+] Chuỗi chứng thư số gồm " + certs.length + " chứng chỉ:");
                for (int i = 0; i < certs.length; i++) {
                    X509Certificate x509 = (X509Certificate) certs[i];
                    System.out.println("    - Chứng chỉ [" + i + "]:");
                    System.out.println("      * Chủ thể (Subject): " + x509.getSubjectDN());
                    System.out.println("      * Tổ chức cấp (Issuer): " + x509.getIssuerDN());
                    System.out.println("      * Hiệu lực từ: " + sdf.format(x509.getNotBefore()) + " đến " + sdf.format(x509.getNotAfter()));
                }
            }
            System.out.println("\n====== HOÀN TẤT XÁC THỰC ======");
            
        } catch (Exception e) {
            System.err.println("Lỗi trong quá trình xác thực PDF:");
            e.printStackTrace();
        }
    }
}
