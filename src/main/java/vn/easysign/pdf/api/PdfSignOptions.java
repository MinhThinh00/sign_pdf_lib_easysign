package vn.easysign.pdf.api;

public class PdfSignOptions {

    private boolean visible = false;
    private int pageNumber = 1;
    private float visibleX = 0;
    private float visibleY = 0;
    private float visibleWidth = 150;
    private float visibleHeight = 50;

    private byte[] imageBytes;

    private String searchText;
    private boolean multiSign = false;
    private int orderPage = 1; // 1: first page, 0: last page, 0: last page
    private int orderPosition = 1; // 1: first position, 0: last position, 0: last position
    private String searchPosition = "CENTER";
    private int distanceFormatPosition = 0;
    private int horizontalDistance = 0;

    private java.util.Date signDate;

    public java.util.Date getSignDate() {
        return signDate;
    }

    public void setSignDate(java.util.Date signDate) {
        this.signDate = signDate;
    }

    private java.util.List<PdfSignOptions> multipleLocations;

    public PdfSignOptions() {}

    public boolean isVisible() {
        return visible;
    }

    public void setVisible(boolean visible) {
        this.visible = visible;
    }

    public int getPageNumber() {
        return pageNumber;
    }

    public void setPageNumber(int pageNumber) {
        this.pageNumber = pageNumber;
    }

    public float getVisibleX() {
        return visibleX;
    }

    public void setVisibleX(float visibleX) {
        this.visibleX = visibleX;
    }

    public float getVisibleY() {
        return visibleY;
    }

    public void setVisibleY(float visibleY) {
        this.visibleY = visibleY;
    }

    public float getVisibleWidth() {
        return visibleWidth;
    }

    public void setVisibleWidth(float visibleWidth) {
        this.visibleWidth = visibleWidth;
    }

    public float getVisibleHeight() {
        return visibleHeight;
    }

    public void setVisibleHeight(float visibleHeight) {
        this.visibleHeight = visibleHeight;
    }

    public byte[] getImageBytes() {
        return imageBytes;
    }

    public void setImageBytes(byte[] imageBytes) {
        this.imageBytes = imageBytes;
    }

    public String getSearchText() {
        return searchText;
    }

    public void setSearchText(String searchText) {
        this.searchText = searchText;
    }

    public boolean isMultiSign() {
        return multiSign;
    }

    public void setMultiSign(boolean multiSign) {
        this.multiSign = multiSign;
    }

    public int getOrderPage() {
        return orderPage;
    }

    public void setOrderPage(int orderPage) {
        this.orderPage = orderPage;
    }

    public int getOrderPosition() {
        return orderPosition;
    }

    public void setOrderPosition(int orderPosition) {
        this.orderPosition = orderPosition;
    }

    public String getSearchPosition() {
        return searchPosition;
    }

    public void setSearchPosition(String searchPosition) {
        this.searchPosition = searchPosition;
    }

    public int getDistanceFormatPosition() {
        return distanceFormatPosition;
    }

    public void setDistanceFormatPosition(int distanceFormatPosition) {
        this.distanceFormatPosition = distanceFormatPosition;
    }

    public int getHorizontalDistance() {
        return horizontalDistance;
    }

    public void setHorizontalDistance(int horizontalDistance) {
        this.horizontalDistance = horizontalDistance;
    }

    public java.util.List<PdfSignOptions> getMultipleLocations() {
        return multipleLocations;
    }

    public void setMultipleLocations(java.util.List<PdfSignOptions> multipleLocations) {
        this.multipleLocations = multipleLocations;
    }
}
