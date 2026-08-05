package vn.easysign.pdf.crypto;

import org.bouncycastle.cert.jcajce.JcaCertStore;
import org.bouncycastle.cms.*;
import org.bouncycastle.cms.jcajce.JcaSignerInfoGeneratorBuilder;
import org.bouncycastle.operator.ContentSigner;
import org.bouncycastle.operator.jcajce.JcaContentSignerBuilder;
import org.bouncycastle.operator.jcajce.JcaDigestCalculatorProviderBuilder;

import java.io.InputStream;
import java.security.PrivateKey;
import java.security.cert.Certificate;
import java.security.cert.X509Certificate;
import java.util.Arrays;

public class CmsSignatureBuilder {
    public static byte[] createPKCS7Signature(InputStream contentToSign, PrivateKey privateKey, Certificate[] chain, String hashAlgorithm) throws Exception {
        X509Certificate signCert = (X509Certificate) chain[0];
        
        // 1. Tạo ContentSigner (Mã hóa Hash bằng Private Key)
        ContentSigner signer = new JcaContentSignerBuilder(hashAlgorithm + "withRSA")
                .setProvider("BC")
                .build(privateKey);
                
        // 2. Chứa chứng thư số vào Store
        JcaCertStore certStore = new JcaCertStore(Arrays.asList(chain));
        
        // 3. Khởi tạo CMSSignedDataGenerator
        CMSSignedDataGenerator gen = new CMSSignedDataGenerator();
        gen.addSignerInfoGenerator(new JcaSignerInfoGeneratorBuilder(
                new JcaDigestCalculatorProviderBuilder().setProvider("BC").build())
                .build(signer, signCert));
        gen.addCertificates(certStore);
        
        byte[] contentBytes = org.apache.pdfbox.io.IOUtils.toByteArray(contentToSign);
        CMSTypedData msg = new CMSProcessableByteArray(contentBytes);
        CMSSignedData signedData = gen.generate(msg, false); // false = CAdES detached (không đính kèm content vào chữ ký)
        
        return signedData.getEncoded();
    }
}
