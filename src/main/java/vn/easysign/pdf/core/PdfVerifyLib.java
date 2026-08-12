package vn.easysign.pdf.core;

import java.io.InputStream;
import java.security.Security;
import java.security.cert.Certificate;
import java.security.cert.X509Certificate;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collection;
import java.util.List;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.interactive.digitalsignature.PDSignature;
import org.bouncycastle.cert.X509CertificateHolder;
import org.bouncycastle.cert.jcajce.JcaX509CertificateConverter;
import org.bouncycastle.cms.CMSProcessableByteArray;
import org.bouncycastle.cms.CMSSignedData;
import org.bouncycastle.cms.SignerInformation;
import org.bouncycastle.cms.SignerInformationStore;
import org.bouncycastle.cms.jcajce.JcaSimpleSignerInfoVerifierBuilder;
import org.bouncycastle.jce.provider.BouncyCastleProvider;
import org.bouncycastle.util.Store;

public class PdfVerifyLib implements AutoCloseable {

    private PDDocument document;
    private byte[] documentBytes;

    static {
        if (Security.getProvider(BouncyCastleProvider.PROVIDER_NAME) == null) {
            Security.addProvider(new BouncyCastleProvider());
        }
    }

    public PdfVerifyLib(InputStream pdfStream) throws Exception {
        this.documentBytes = org.apache.pdfbox.io.IOUtils.toByteArray(pdfStream);
        this.document = PDDocument.load(documentBytes);
    }

    public List<String> getSignatureNames() {
        List<String> names = new ArrayList<>();
        try {
            for (PDSignature sig : document.getSignatureDictionaries()) {
                names.add(sig.getName());
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return names;
    }

    public PdfSignatureInfo readSignatureData(String name) throws Exception {
        PDSignature targetSig = null;
        for (PDSignature sig : document.getSignatureDictionaries()) {
            if (name.equals(sig.getName())) {
                targetSig = sig;
                break;
            }
        }

        if (targetSig == null) {
            throw new Exception("Signature not found: " + name);
        }

        byte[] signatureContents = targetSig.getContents(documentBytes);
        byte[] signedContent = targetSig.getSignedContent(documentBytes);

        // BouncyCastle CMS SignedData for detached signature
        CMSSignedData cms = new CMSSignedData(new CMSProcessableByteArray(signedContent), signatureContents);
        Store<X509CertificateHolder> certStore = cms.getCertificates();
        SignerInformationStore signers = cms.getSignerInfos();

        if (signers.getSigners().isEmpty()) {
            throw new Exception("No signers found in signature");
        }

        SignerInformation signer = signers.getSigners().iterator().next();
        Collection<X509CertificateHolder> matches = certStore.getMatches(signer.getSID());
        if (matches.isEmpty()) {
            throw new Exception("Signer certificate not found");
        }

        X509CertificateHolder certHolder = matches.iterator().next();
        X509Certificate signCert = new JcaX509CertificateConverter().setProvider("BC").getCertificate(certHolder);

        // Extract all certs for chain (Signer first, then issuers)
        List<Certificate> chainList = new ArrayList<>();
        chainList.add(signCert);
        Collection<X509CertificateHolder> allCerts = certStore.getMatches(null);
        for (X509CertificateHolder ch : allCerts) {
            if (!ch.equals(certHolder)) {
                chainList.add(new JcaX509CertificateConverter().setProvider("BC").getCertificate(ch));
            }
        }

        // Verify mathematically and verify PDF byte range hash integrity
        boolean isIntegrityAndAuthenticity = false;
        try {
            isIntegrityAndAuthenticity = signer.verify(new JcaSimpleSignerInfoVerifierBuilder().setProvider("BC").build(signCert));
        } catch (Exception e) {
            isIntegrityAndAuthenticity = false;
        }

        Calendar signDate = targetSig.getSignDate();

        return new PdfSignatureInfo(name, chainList.toArray(new Certificate[0]), isIntegrityAndAuthenticity, signDate);
    }

    public boolean signatureCoversWholeDocument(String name) throws Exception {
        PDSignature targetSig = null;
        for (PDSignature sig : document.getSignatureDictionaries()) {
            if (name.equals(sig.getName())) {
                targetSig = sig;
                break;
            }
        }
        if (targetSig == null) return false;

        int[] byteRange = targetSig.getByteRange();
        if (byteRange.length != 4) return false;

        long fileLen = documentBytes.length;
        // Verify gap exactly matches file boundary
        return byteRange[0] == 0 && (byteRange[2] + byteRange[3] == fileLen);
    }

    public int getRevision(String name) throws Exception {
        int index = 1;
        for (PDSignature sig : document.getSignatureDictionaries()) {
            if (name.equals(sig.getName())) {
                return index;
            }
            index++;
        }
        return 0;
    }

    public int getTotalRevisions() throws Exception {
        return document.getSignatureDictionaries().size();
    }

    @Override
    public void close() throws Exception {
        if (document != null) {
            document.close();
        }
    }
}
