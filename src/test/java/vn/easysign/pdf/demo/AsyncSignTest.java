package vn.easysign.pdf.demo;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.interactive.digitalsignature.ExternalSigningSupport;
import org.apache.pdfbox.pdmodel.interactive.digitalsignature.PDSignature;
import org.apache.pdfbox.pdmodel.interactive.digitalsignature.SignatureOptions;
import org.apache.pdfbox.io.IOUtils;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.Calendar;

public class AsyncSignTest {
    public static void main(String[] args) throws Exception {
        PDDocument document = new PDDocument();
        document.addPage(new org.apache.pdfbox.pdmodel.PDPage());
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        document.save(baos);
        document.close();

        byte[] pdfBytes = baos.toByteArray();
        
        PDDocument doc2 = PDDocument.load(pdfBytes);
        PDSignature signature = new PDSignature();
        signature.setFilter(PDSignature.FILTER_ADOBE_PPKLITE);
        signature.setSubFilter(PDSignature.SUBFILTER_ADBE_PKCS7_DETACHED);
        signature.setName("Test");
        signature.setSignDate(Calendar.getInstance());

        SignatureOptions signatureOptions = new SignatureOptions();
        signatureOptions.setPreferredSignatureSize(8192 * 2);
        doc2.addSignature(signature, signatureOptions);

        FileOutputStream fos = new FileOutputStream("temp_async.pdf");
        ExternalSigningSupport externalSigning = doc2.saveIncrementalForExternalSigning(fos);
        
        InputStream content = externalSigning.getContent();
        byte[] toSign = IOUtils.toByteArray(content);
        System.out.println("To sign length: " + toSign.length);
        
        // Let's see if we can close fos or if we MUST call setSignature
        // Instead of calling setSignature, what if we inject it manually later?
        byte[] dummySig = new byte[8192 * 2];
        for(int i=0; i<dummySig.length; i++) dummySig[i] = 0;
        // externalSigning.setSignature(dummySig);
        
        System.out.println("Done phase 1");
    }
}
