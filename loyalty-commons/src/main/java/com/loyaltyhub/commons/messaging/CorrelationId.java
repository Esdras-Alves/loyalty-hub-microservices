package com.loyaltyhub.commons.messaging;

/**
 * Chaves usadas para propagar o correlation id entre HTTP, outbox e mensagens.
 */
public final class CorrelationId {

    public static final String HTTP_HEADER = "X-Correlation-Id";
    public static final String MESSAGE_HEADER = "x-correlation-id";
    public static final String MDC_KEY = "correlationId";

    private CorrelationId() {
    }
}
