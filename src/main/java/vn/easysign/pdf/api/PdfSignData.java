package vn.easysign.pdf.api;

import java.util.Date;

public class PdfSignData {

    private String tempFilePath;
    private byte[] hashToSign;
    private byte[] documentHash;
    private Date signDate;
    private String signatureFieldName;

    public String getTempFilePath() {
        return tempFilePath;
    }

    public void setTempFilePath(String tempFilePath) {
        this.tempFilePath = tempFilePath;
    }

    public byte[] getHashToSign() {
        return hashToSign;
    }

    public void setHashToSign(byte[] hashToSign) {
        this.hashToSign = hashToSign;
    }

    public byte[] getDocumentHash() {
        return documentHash;
    }

    public void setDocumentHash(byte[] documentHash) {
        this.documentHash = documentHash;
    }

    public Date getSignDate() {
        return signDate;
    }

    public void setSignDate(Date signDate) {
        this.signDate = signDate;
    }

    public String getSignatureFieldName() {
        return signatureFieldName;
    }

    public void setSignatureFieldName(String signatureFieldName) {
        this.signatureFieldName = signatureFieldName;
    }

    /**
     * Xóa file tạm trên đĩa cứng.
     * Nên gọi hàm này trong khối finally ở phía client nếu tiến trình ký (HSM) bị lỗi giữa chừng
     * để tránh rác ổ cứng. Nếu insertSignature thành công, nó sẽ tự gọi hàm này.
     */
    public void cleanup() {
        if (this.tempFilePath != null) {
            java.io.File f = new java.io.File(this.tempFilePath);
            if (f.exists()) {
                f.delete();
            }
            this.tempFilePath = null;
        }
    }
}
