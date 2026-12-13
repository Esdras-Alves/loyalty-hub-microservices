package com.loyaltyhub.commons.web;

/**
 * Violação de regra de negócio, exposta como HTTP 422 com um código estável para o front-end.
 */
public class BusinessRuleException extends RuntimeException {

    private final String code;

    public BusinessRuleException(String code, String message) {
        super(message);
        this.code = code;
    }

    public String getCode() {
        return code;
    }
}
