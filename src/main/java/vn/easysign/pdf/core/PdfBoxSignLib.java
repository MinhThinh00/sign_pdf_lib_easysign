package vn.easysign.pdf.core;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.interactive.digitalsignature.PDSignature;
import org.apache.pdfbox.pdmodel.interactive.digitalsignature.SignatureOptions;
import org.apache.pdfbox.pdmodel.interactive.digitalsignature.ExternalSigningSupport;

import java.io.InputStream;
import java.io.OutputStream;
import java.security.PrivateKey;
import java.security.cert.Certificate;
import java.util.Calendar;

public class PdfBoxSignLib {
    
    // Hàm này kết hợp cả luồng preSign và insertSignature
    public void signPdfInvisible(InputStream pdfInputStream, OutputStream pdfOutputStream, PrivateKey privateKey, Certificate[] chain, String hashAlg) throws Exception {
        
        try (PDDocument document = PDDocument.load(pdfInputStream)) {
             
            // 1. Tạo object chữ ký
            PDSignature signature = new PDSignature();
            signature.setFilter(PDSignature.FILTER_ADOBE_PPKLITE);
            signature.setSubFilter(PDSignature.SUBFILTER_ADBE_PKCS7_DETACHED);
            signature.setName("Tên Người Ký"); 
            signature.setSignDate(Calendar.getInstance());

            // 2. Gắn chữ ký vào tài liệu
            SignatureOptions signatureOptions = new SignatureOptions();
            signatureOptions.setPreferredSignatureSize(8192 * 2); // Kích thước dự phòng cho khối PKCS#7
            document.addSignature(signature, signatureOptions);

            // 3. Chuẩn bị object ExternalSignature (Cầu nối với BouncyCastle ta vừa viết)
            PdfBoxExternalSignature customSignature = new PdfBoxExternalSignature(privateKey, chain, hashAlg);

            // 4. Khởi tạo tiến trình lưu gia tăng (Incremental Save)
            ExternalSigningSupport externalSigning = document.saveIncrementalForExternalSigning(pdfOutputStream);
            
            // 5. Tính toán chữ ký (byte[]) từ nội dung file PDF
            byte[] cmsSignature = customSignature.sign(externalSigning.getContent());
            
            // 6. Nhúng chữ ký vào file
            externalSigning.setSignature(cmsSignature);
        }
    }
}
