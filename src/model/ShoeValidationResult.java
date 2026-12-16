package model;

public class ShoeValidationResult {

    private final boolean valid;
    private final String message;

    public ShoeValidationResult(boolean valid, String message) {
        this.valid = valid;
        this.message = message;
    }

    public boolean isValid() {
        return valid;
    }

    public String getMessage() {
        return message;
    }

    public static ShoeValidationResult ok() {
        return new ShoeValidationResult(true, "OK");
    }

    public static ShoeValidationResult error(String message) {
        return new ShoeValidationResult(false, message);
    }
}