package vn.easysign.pdf.core;

import java.security.cert.Certificate;
import java.util.Calendar;

public class PdfSignatureInfo {

    private String signatureName;
    private Certificate[] signCertificateChain;
    private boolean isIntegrityAndAuthenticity;
    private Calendar signDate;

    public PdfSignatureInfo(String signatureName, Certificate[] signCertificateChain, boolean isIntegrityAndAuthenticity, Calendar signDate) {
        this.signatureName = signatureName;
        this.signCertificateChain = signCertificateChain;
        this.isIntegrityAndAuthenticity = isIntegrityAndAuthenticity;
        this.signDate = signDate;
    }

    public String getSignatureName() {
        return signatureName;
    }

    public Certificate[] getSignCertificateChain() {
        return signCertificateChain;
    }

    public boolean verifySignatureIntegrityAndAuthenticity() {
        return isIntegrityAndAuthenticity;
    }

    public Calendar getSignDate() {
        return signDate;
    }
}
