package com.xinrun.system.service.gcp;

/**
 * Exception representing an error returned by Google Cloud REST APIs.
 */
public class GcpApiException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    private final int httpStatus;
    private final String gcpStatus;

    public GcpApiException(int httpStatus, String gcpStatus, String message) {
        super(message);
        this.httpStatus = httpStatus;
        this.gcpStatus = gcpStatus;
    }

    public GcpApiException(String message, Throwable cause) {
        super(message, cause);
        this.httpStatus = 0;
        this.gcpStatus = "";
    }

    public int getHttpStatus() {
        return httpStatus;
    }

    public String getGcpStatus() {
        return gcpStatus;
    }

    public boolean isRetryableHttpError() {
        return httpStatus == 429 || httpStatus == 500 || httpStatus == 502 || httpStatus == 503 || httpStatus == 504;
    }
}
