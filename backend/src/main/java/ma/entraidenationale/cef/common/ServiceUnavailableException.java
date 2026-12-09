package ma.entraidenationale.cef.common;

/** Service externe indisponible ou non configuré. HTTP 503. */
public class ServiceUnavailableException extends RuntimeException {

    private final String code;

    public ServiceUnavailableException(String code, String message) {
        super(message);
        this.code = code;
    }

    public String getCode() {
        return code;
    }
}
