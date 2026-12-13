package com.loyaltyhub.notification;

import com.loyaltyhub.commons.events.PointsCredited;
import com.loyaltyhub.commons.events.PointsDebitRejected;
import com.loyaltyhub.commons.events.PointsExpired;
import com.loyaltyhub.commons.events.RedemptionConfirmed;
import com.loyaltyhub.commons.events.RedemptionRejected;
import org.springframework.stereotype.Component;

import java.text.NumberFormat;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Monta o texto das notificações em português a partir dos eventos de domínio.
 */
@Component
public class NotificationComposer {

    private static final Locale PT_BR = Locale.of("pt", "BR");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy")
            .withZone(ZoneId.of("America/Sao_Paulo"));

    public Notification compose(PointsCredited e) {
        return new Notification(e.eventId().toString(), e.customerId(), NotificationType.POINTS_CREDITED,
                "Você ganhou %s pontos!".formatted(points(e.points())),
                "Seu novo saldo é de %s pontos. Esses pontos são válidos até %s."
                        .formatted(points(e.balance()), DATE.format(e.expiresAt())));
    }

    public Notification compose(PointsExpired e) {
        return new Notification(e.eventId().toString(), e.customerId(), NotificationType.POINTS_EXPIRED,
                "%s pontos expiraram".formatted(points(e.points())),
                "Seu saldo atual é de %s pontos. Fique de olho nas datas de validade!".formatted(points(e.balance())));
    }

    public Notification compose(RedemptionConfirmed e) {
        return new Notification(e.eventId().toString(), e.customerId(), NotificationType.REDEMPTION_CONFIRMED,
                "Resgate confirmado: %s".formatted(e.rewardName()),
                "Usamos %s pontos no seu resgate. Aproveite!".formatted(points(e.points())));
    }

    public Notification compose(RedemptionRejected e) {
        String reason = PointsDebitRejected.INSUFFICIENT_BALANCE.equals(e.reason())
                ? "você não tinha pontos suficientes"
                : "ocorreu um problema ao processar o pedido";
        return new Notification(e.eventId().toString(), e.customerId(), NotificationType.REDEMPTION_REJECTED,
                "Não foi possível resgatar %s".formatted(e.rewardName()),
                "O resgate foi cancelado porque %s. Nenhum ponto foi debitado.".formatted(reason));
    }

    private static String points(long value) {
        return NumberFormat.getIntegerInstance(PT_BR).format(value);
    }
}
