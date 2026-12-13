package com.loyaltyhub.commons.events;

/**
 * Nomes de exchanges e routing keys compartilhados entre os serviços.
 */
public final class LoyaltyTopology {

    public static final String EVENTS_EXCHANGE = "loyalty.events";
    public static final String DEAD_LETTER_EXCHANGE = "loyalty.events.dlx";

    public static final String PURCHASE_REGISTERED = "purchase.registered";
    public static final String POINTS_CREDITED = "points.credited";
    public static final String POINTS_DEBITED = "points.debited";
    public static final String POINTS_DEBIT_REJECTED = "points.debit-rejected";
    public static final String POINTS_EXPIRED = "points.expired";
    public static final String REDEMPTION_REQUESTED = "redemption.requested";
    public static final String REDEMPTION_CONFIRMED = "redemption.confirmed";
    public static final String REDEMPTION_REJECTED = "redemption.rejected";

    private LoyaltyTopology() {
    }
}
