package com.loyaltyhub.rewards.redemption;

public enum RedemptionStatus {
    /** Estoque reservado, aguardando o débito de pontos no ledger. */
    PENDING,
    CONFIRMED,
    REJECTED
}
