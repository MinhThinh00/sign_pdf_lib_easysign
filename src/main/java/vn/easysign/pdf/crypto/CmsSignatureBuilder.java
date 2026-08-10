package vn.easysign.pdf.crypto;

import org.bouncycastle.asn1.cms.CMSAttributes;
import org.bouncycastle.asn1.cms.Time;
import org.bouncycastle.asn1.cms.Attribute;
import org.bouncycastle.asn1.DERSet;
import org.bouncycastle.asn1.DEROctetString;
import org.bouncycastle.cert.jcajce.JcaCertStore;
import org.bouncycastle.cms.*;
import org.bouncycastle.cms.jcajce.JcaSignerInfoGeneratorBuilder;
import org.bouncycastle.operator.ContentSigner;
import org.bouncycastle.asn1.x509.AlgorithmIdentifier;
import org.bouncycastle.operator.DefaultSignatureAlgorithmIdentifierFinder;
import org.bouncycastle.operator.DefaultDigestAlgorithmIdentifierFinder;
import org.bouncycastle.operator.jcajce.JcaDigestCalculatorProviderBuilder;
import org.bouncycastle.asn1.ess.ESSCertIDv2;
import org.bouncycastle.asn1.ess.SigningCertificateV2;

import vn.easysign.pdf.api.TSAClient;

import java.io.ByteArrayOutputStream;
import java.io.OutputStream;
import java.security.cert.Certificate;
import java.security.cert.X509Certificate;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Date;
import java.util.Hashtable;
import java.util.List;
import java.util.Map;
import org.bouncycastle.asn1.ASN1InputStream;
import org.bouncycastle.asn1.ASN1Primitive;
import org.bouncycastle.asn1.ASN1ObjectIdentifier;
import org.bouncycastle.asn1.cms.AttributeTable;

public class CmsSignatureBuilder {

    public static byte[] getAuthenticatedAttributesHash(byte[] documentHash, Certificate[] chain, String hashAlg, Date signDate) throws Exception {
        ByteArrayOutputStream capturedAttrs = new ByteArrayOutputStream();
        ContentSigner dummySigner = new ContentSigner() {
            public AlgorithmIdentifier getAlgorithmIdentifier() {
                return new DefaultSignatureAlgorithmIdentifierFinder().find(hashAlg + "withRSA");
            }
            public OutputStream getOutputStream() { return capturedAttrs; }
            public byte[] getSignature() { return new byte[0]; }
        };

        buildCMS(documentHash, chain, dummySigner, signDate);

        byte[] authAttrs = capturedAttrs.toByteArray();
        return authAttrs;
    }

    public static byte[] buildCMSSignature(byte[] documentHash, byte[] rawRsaSignature, Certificate[] chain, String hashAlg, Date signDate, TSAClient tsaClient) throws Exception {
        ContentSigner externalSigner = new ContentSigner() {
            public AlgorithmIdentifier getAlgorithmIdentifier() {
                return new DefaultSignatureAlgorithmIdentifierFinder().find(hashAlg + "withRSA");
            }
            public OutputStream getOutputStream() { return new ByteArrayOutputStream(); } 
            public byte[] getSignature() { return rawRsaSignature; }
        };

        CMSSignedData signedData = buildCMS(documentHash, chain, externalSigner, signDate);
        
        if (tsaClient != null) {
            signedData = signTimeStamps(signedData, tsaClient);
        }

        return signedData.getEncoded();
    }

    private static CMSSignedData signTimeStamps(CMSSignedData signedData, TSAClient tsaClient) throws Exception {
        SignerInformationStore signerStore = signedData.getSignerInfos();
        List<SignerInformation> newSigners = new ArrayList<>();

        for (SignerInformation signer : signerStore.getSigners()) {
            byte[] signature = signer.getSignature();
            MessageDigest md = tsaClient.getMessageDigest();
            byte[] hash = md.digest(signature);
            byte[] tsToken = tsaClient.getTimeStampToken(hash);

            if (tsToken != null) {
                try (ASN1InputStream asn1is = new ASN1InputStream(tsToken)) {
                    ASN1Primitive tsSeq = asn1is.readObject();
                    
                    Attribute timestampAttr = new Attribute(
                            org.bouncycastle.asn1.pkcs.PKCSObjectIdentifiers.id_aa_signatureTimeStampToken,
                            new DERSet(tsSeq)
                    );
                    
                    AttributeTable unsignedAttrTable = signer.getUnsignedAttributes();
                    Hashtable<ASN1ObjectIdentifier, Attribute> unsignedAttrs = 
                            unsignedAttrTable != null ? unsignedAttrTable.toHashtable() : new Hashtable<>();
                    
                    unsignedAttrs.put(timestampAttr.getAttrType(), timestampAttr);
                    
                    SignerInformation newSigner = SignerInformation.replaceUnsignedAttributes(
                            signer, 
                            new AttributeTable(unsignedAttrs)
                    );
                    newSigners.add(newSigner);
                }
            } else {
                newSigners.add(signer);
            }
        }

        return CMSSignedData.replaceSigners(signedData, new SignerInformationStore(newSigners));
    }

    private static CMSSignedData buildCMS(byte[] documentHash, Certificate[] chain, ContentSigner signer, Date signDate) throws Exception {
        X509Certificate signCert = (X509Certificate) chain[0];
        JcaCertStore certStore = new JcaCertStore(Arrays.asList(chain));
        
        CMSSignedDataGenerator gen = new CMSSignedDataGenerator();
        
        // Cố định SigningTime, MessageDigest, và SigningCertificateV2
        CMSAttributeTableGenerator attrGen = new DefaultSignedAttributeTableGenerator() {
            @Override
            protected Hashtable createStandardAttributeTable(Map parameters) {
                Hashtable table = super.createStandardAttributeTable(parameters);
                table.put(CMSAttributes.signingTime, new Attribute(CMSAttributes.signingTime, new DERSet(new Time(signDate))));
                table.put(CMSAttributes.messageDigest, new Attribute(CMSAttributes.messageDigest, new DERSet(new DEROctetString(documentHash))));
                
                try {
                    AlgorithmIdentifier hashAlgId = new DefaultDigestAlgorithmIdentifierFinder().find("SHA-256");
                    byte[] certHash = MessageDigest.getInstance("SHA-256").digest(signCert.getEncoded());
                    ESSCertIDv2 certId = new ESSCertIDv2(hashAlgId, certHash);
                    SigningCertificateV2 sigCertV2 = new SigningCertificateV2(new ESSCertIDv2[]{certId});
                    
                    Attribute certAttr = new Attribute(org.bouncycastle.asn1.pkcs.PKCSObjectIdentifiers.id_aa_signingCertificateV2, new DERSet(sigCertV2));
                    table.put(org.bouncycastle.asn1.pkcs.PKCSObjectIdentifiers.id_aa_signingCertificateV2, certAttr);
                } catch (Exception e) {
                    throw new RuntimeException("Failed to generate SigningCertificateV2", e);
                }
                
                return table;
            }
        };

        JcaSignerInfoGeneratorBuilder sigBuilder = new JcaSignerInfoGeneratorBuilder(new JcaDigestCalculatorProviderBuilder().setProvider("BC").build());
        sigBuilder.setSignedAttributeGenerator(attrGen);

        gen.addSignerInfoGenerator(sigBuilder.build(signer, signCert));
        gen.addCertificates(certStore);
        
        // Dummy msg
        CMSTypedData msg = new CMSTypedData() {
            public org.bouncycastle.asn1.ASN1ObjectIdentifier getContentType() { return org.bouncycastle.asn1.cms.CMSObjectIdentifiers.data; }
            public void write(OutputStream out) {}
            public Object getContent() { return null; }
        };

        return gen.generate(msg, false); // false = detached
    }
}
