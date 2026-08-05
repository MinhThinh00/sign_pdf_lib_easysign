package vn.easysign.pdf.demo;

import vn.easysign.pdf.api.EasyPdfSigner;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.security.KeyStore;
import java.security.PrivateKey;
import java.security.Security;
import java.security.cert.Certificate;
import java.util.Enumeration;
import org.bouncycastle.jce.provider.BouncyCastleProvider;

public class DemoSign {

    static {
        // Đăng ký BouncyCastle Provider để hỗ trợ các chuẩn mã hóa mới nhất
        if (Security.getProvider(BouncyCastleProvider.PROVIDER_NAME) == null) {
            Security.addProvider(new BouncyCastleProvider());
        }
    }

    public static void main(String[] args) {
        try {
            String p12FileName = "676CF3ACCA2C74423C037BC0621C8009_12345678.p12";
            String pin = "12345678";
            
            // Lấy đường dẫn tuyệt đối của thư mục resource/cert
            String resourcePath = "src/main/resources/cert/";
            String p12FilePath = resourcePath + p12FileName;

            String inputPdfPath = "C:\\Users\\admin\\Downloads\\tets.pdf";
            String outputPdfPath = "C:\\Users\\admin\\Downloads\\pdf_lib_signed.pdf";

            File p12File = new File(p12FilePath);
            if (!p12File.exists()) {
                System.err.println("❌ Không tìm thấy file keystore tại: " + p12File.getAbsolutePath());
                System.err.println("Vui lòng copy file .p12 của bạn vào thư mục src/main/resources/cert/");
                return;
            }
            
            File pdfFile = new File(inputPdfPath);
            if (!pdfFile.exists()) {
                System.err.println("Vui lòng copy 1 file PDF tên là 'sample.pdf' vào thư mục gốc của project (ngang hàng pom.xml)");
                return;
            }

            // 2. Load Keystore (đọc file .p12)
            System.out.println("1. Đang đọc file chứng thư số: " + p12FileName);
            KeyStore ks = KeyStore.getInstance("PKCS12");
            try (FileInputStream fis = new FileInputStream(p12File)) {
                ks.load(fis, pin.toCharArray());
            }

            // 3. Lấy Private Key và Certificate Chain
            String alias = null;
            Enumeration<String> aliases = ks.aliases();
            while (aliases.hasMoreElements()) {
                alias = aliases.nextElement();
                if (ks.isKeyEntry(alias)) {
                    break;
                }
            }
            
            if (alias == null) {
                System.err.println("❌ Không tìm thấy Private Key trong file .p12");
                return;
            }

            PrivateKey privateKey = (PrivateKey) ks.getKey(alias, pin.toCharArray());
            Certificate[] chain = ks.getCertificateChain(alias);
            System.out.println("   -> Đã lấy thành công PrivateKey và Certificate (Subject: " + chain[0].toString().split("\n")[0] + ")");

            // 4. ký số
            System.out.println("2. Đang tiến hành ký số file PDF...");
            EasyPdfSigner signer = new EasyPdfSigner();
            
            try (FileInputStream pdfInput = new FileInputStream(pdfFile);
                 FileOutputStream pdfOutput = new FileOutputStream(outputPdfPath)) {
                signer.signInvisible(pdfInput, pdfOutput, privateKey, chain, "SHA256");
            }

            System.out.println("✅ KÝ SỐ THÀNH CÔNG!");
            System.out.println("📂 File PDF sau khi ký đã được lưu tại: " + new File(outputPdfPath).getAbsolutePath());

        } catch (Exception e) {
            System.err.println("❌ CÓ LỖI XẢY RA TRONG QUÁ TRÌNH KÝ: ");
            e.printStackTrace();
        }
    }
}
