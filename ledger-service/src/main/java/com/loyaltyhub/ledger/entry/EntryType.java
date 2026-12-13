package com.loyaltyhub.ledger.entry;

public enum EntryType {
    /** Pontos ganhos em uma compra. */
    CREDIT,
    /** Pontos usados em um resgate. */
    DEBIT,
    /** Pontos que venceram sem uso. */
    EXPIRATION
}
