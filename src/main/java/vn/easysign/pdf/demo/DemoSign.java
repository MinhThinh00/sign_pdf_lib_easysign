package vn.easysign.pdf.demo;

import vn.easysign.pdf.api.EasyPdfSigner;
import vn.easysign.pdf.api.PdfSignData;
import org.bouncycastle.asn1.ASN1ObjectIdentifier;
import org.bouncycastle.tsp.TimeStampToken;
import org.bouncycastle.tsp.TimeStampTokenGenerator;
import org.bouncycastle.cms.jcajce.JcaSignerInfoGeneratorBuilder;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;
import org.bouncycastle.operator.jcajce.JcaDigestCalculatorProviderBuilder;
import org.bouncycastle.tsp.TimeStampRequest;
import org.bouncycastle.tsp.TimeStampRequestGenerator;
import org.bouncycastle.cert.X509v3CertificateBuilder;
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter;
import org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder;
import org.bouncycastle.asn1.x509.ExtendedKeyUsage;
import org.bouncycastle.asn1.x509.KeyPurposeId;
import org.bouncycastle.asn1.x509.Extension;
import vn.easysign.pdf.api.PdfSignOptions;
import vn.easysign.pdf.api.TSAClient;

import javax.security.auth.x500.X500Principal;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.nio.file.Files;
import java.nio.file.Paths;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.KeyStore;
import java.security.MessageDigest;
import java.security.PrivateKey;
import java.security.Security;
import java.security.Signature;
import java.security.cert.Certificate;
import java.security.cert.X509Certificate;
import java.util.Base64;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import java.util.Enumeration;

public class DemoSign {

    static {
        if (Security.getProvider(BouncyCastleProvider.PROVIDER_NAME) == null) {
            Security.addProvider(new BouncyCastleProvider());
        }
    }

    public static void main(String[] args) {
        try {
            String p12FileName = "676CF3ACCA2C74423C037BC0621C8009_12345678.p12";
            String pin = "12345678";
            String resourcePath = "src/main/resources/cert/";
            String p12FilePath = resourcePath + p12FileName;

            String inputPdfPath = "C:\\Users\\admin\\Downloads\\tets.pdf";
            String outputPdfPath = "C:\\Users\\admin\\Downloads\\pdf_lib_signed.pdf";



            KeyStore ks = KeyStore.getInstance("PKCS12");
            try (FileInputStream fis = new FileInputStream(p12FilePath)) {
                ks.load(fis, pin.toCharArray());
            }
            String alias = null;
            Enumeration<String> aliases = ks.aliases();
            while (aliases.hasMoreElements()) {
                alias = aliases.nextElement();
                if (ks.isKeyEntry(alias)) { break; }
            }
            PrivateKey privateKey = (PrivateKey) ks.getKey(alias, pin.toCharArray());
            Certificate[] chain = ks.getCertificateChain(alias);
            
            // Mock TSA Client sẽ tự tạo chứng thư số TSA (có thuộc tính timeStamping) để pass validation của BouncyCastle
            TSAClient mockTsa = new MockTsaClient();

            // BƯỚC 1: Server tạo Hash...
            System.out.println("BƯỚC 1: Server tạo Hash...");
            EasyPdfSigner signer = new EasyPdfSigner();
            
            PdfSignOptions options = new PdfSignOptions();
            options.setVisible(true);
            String base64Image = new String(Files.readAllBytes(Paths.get("C:\\Users\\admin\\Downloads\\base64_image.txt"))).trim();
            options.setImageBytes(Base64.getDecoder().decode(base64Image));
            options.setSearchText("(Ký, họ tên)");
            options.setSearchPosition("CENTER");
            options.setVisibleWidth(150);
            options.setVisibleHeight(50);
            options.setDistanceFormatPosition(20);
//            options.setOrderPosition(0);
            
            PdfSignData signData = signer.createHash(new FileInputStream(inputPdfPath), "SHA256", chain, mockTsa, options);
            
            String hashBase64 = Base64.getEncoder().encodeToString(signData.getHashToSign());
            System.out.println("Hash to sign (Base64): " + hashBase64);

            System.out.println("2. [HSM] Đang ký mã băm bằng Private Key...");
            Signature rsaSigner = Signature.getInstance("SHA256withRSA");
            rsaSigner.initSign(privateKey);
            rsaSigner.update(signData.getHashToSign());
            byte[] rawSignatureBytes = rsaSigner.sign();
            
            String externalSignatureBase64 = Base64.getEncoder().encodeToString(rawSignatureBytes);
            System.out.println("   -> Chữ ký HSM trả về (Base64): " + externalSignatureBase64);

            System.out.println("BƯỚC 3: Server nhúng chữ ký vào PDF...");
            try (FileOutputStream finalPdfOutput = new FileOutputStream(outputPdfPath)) {
                signer.insertSignature(signData, externalSignatureBase64, chain, "SHA256", finalPdfOutput, mockTsa);
            }

            System.out.println("✅ HOÀN TẤT! File đã được ký và lưu tại: " + outputPdfPath);

        } catch (Exception e) {
            System.err.println("❌ CÓ LỖI XẢY RA: ");
            e.printStackTrace();
        }
    }
    
    /**
     * Giả lập TSA Client để test
     */
    private static class MockTsaClient implements TSAClient {
        private final PrivateKey privateKey;
        private final X509Certificate cert;
        
        public MockTsaClient() throws Exception {
            // Tự sinh một cặp khóa và chứng thư số giả cho TSA
            KeyPairGenerator kpg = KeyPairGenerator.getInstance("RSA");
            kpg.initialize(2048);
            KeyPair kp = kpg.generateKeyPair();
            
            X500Principal subject = new X500Principal("CN=Mock TSA, O=Test");
            X509v3CertificateBuilder builder = new JcaX509v3CertificateBuilder(
                    subject, java.math.BigInteger.valueOf(System.currentTimeMillis()), 
                    new java.util.Date(System.currentTimeMillis() - 86400000), 
                    new java.util.Date(System.currentTimeMillis() + 86400000), 
                    subject, kp.getPublic());
            
            // BẮT BUỘC: Chứng thư TSA phải có thuộc tính ExtendedKeyUsage: timeStamping (Critical)
            builder.addExtension(Extension.extendedKeyUsage, true, new ExtendedKeyUsage(KeyPurposeId.id_kp_timeStamping));
            
            org.bouncycastle.operator.ContentSigner signer = new JcaContentSignerBuilder("SHA256WithRSA").setProvider("BC").build(kp.getPrivate());
            X509Certificate tsaCert = new JcaX509CertificateConverter().setProvider("BC").getCertificate(builder.build(signer));
            
            this.privateKey = kp.getPrivate();
            this.cert = tsaCert;
        }

        @Override
        public int getTokenSizeEstimate() {
            return 4096;
        }

        @Override
        public MessageDigest getMessageDigest() throws Exception {
            return MessageDigest.getInstance("SHA-256");
        }

        @Override
        public byte[] getTimeStampToken(byte[] imprint) throws Exception {
            TimeStampTokenGenerator tokenGenerator = new TimeStampTokenGenerator(
                    new JcaSignerInfoGeneratorBuilder(new JcaDigestCalculatorProviderBuilder().setProvider("BC").build())
                            .build(new JcaContentSignerBuilder("SHA256withRSA").setProvider("BC").build(privateKey), cert),
                    new JcaDigestCalculatorProviderBuilder().setProvider("BC").build().get(new org.bouncycastle.asn1.x509.AlgorithmIdentifier(new ASN1ObjectIdentifier("2.16.840.1.101.3.4.2.1"))),
                    new ASN1ObjectIdentifier("1.2.3.4.5")
            );
            
            TimeStampRequestGenerator reqGen = new TimeStampRequestGenerator();
            TimeStampRequest req = reqGen.generate(new ASN1ObjectIdentifier("2.16.840.1.101.3.4.2.1"), imprint, java.math.BigInteger.valueOf(System.currentTimeMillis()));
            TimeStampToken token = tokenGenerator.generate(req, java.math.BigInteger.valueOf(1), new java.util.Date());
            return token.getEncoded();
        }
    }
}
