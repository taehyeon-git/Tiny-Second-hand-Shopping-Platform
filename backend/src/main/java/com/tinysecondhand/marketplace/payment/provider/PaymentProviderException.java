package com.tinysecondhand.marketplace.payment.provider;

public class PaymentProviderException extends RuntimeException {
    private final boolean indeterminate;

    public PaymentProviderException(String message, boolean indeterminate) {
        super(message);
        this.indeterminate = indeterminate;
    }

    public PaymentProviderException(String message, boolean indeterminate, Throwable cause) {
        super(message, cause);
        this.indeterminate = indeterminate;
    }

    public boolean isIndeterminate() {
        return indeterminate;
    }
}
