package tn.pharmaflow.supplier_service.exception;

public class InventoryException extends BusinessException {
    private final int statutHttp;
    private final Integer statutDistant;

    public InventoryException(String code, int statutHttp, Integer statutDistant, String message) {
        this(code, statutHttp, statutDistant, message, null);
    }

    public InventoryException(String code, int statutHttp, Integer statutDistant, String message, Throwable cause) {
        super(code, message, cause);
        this.statutHttp = statutHttp;
        this.statutDistant = statutDistant;
    }

    public int getStatutHttp() {
        return statutHttp;
    }

    public Integer getStatutDistant() {
        return statutDistant;
    }
}
