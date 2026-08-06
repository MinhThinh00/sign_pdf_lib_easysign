package vn.easysign.pdf.api;

import java.security.MessageDigest;

public interface TSAClient {
    /**
     * Lấy dung lượng dự kiến của Timestamp Token để chừa khoảng trống cho PDF.
     * Thông thường khoảng 4096 (4KB) hoặc hơn tùy TSA.
     */
    int getTokenSizeEstimate();
    
    /**
     * MessageDigest dùng để băm chữ ký trước khi gửi đi TSA.
     * Thông thường TSA sử dụng SHA-256.
     */
    MessageDigest getMessageDigest() throws Exception;
    
    /**
     * Gọi tới server TSA để lấy TimeStampToken.
     * @param imprint byte array là mã băm của chữ ký cần đóng dấu thời gian.
     * @return chuỗi byte của TimeStampToken chuẩn ASN.1.
     */
    byte[] getTimeStampToken(byte[] imprint) throws Exception;
}
