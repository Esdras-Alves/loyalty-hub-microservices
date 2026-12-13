package com.loyaltyhub.notification;

import com.loyaltyhub.commons.events.PointsCredited;
import com.loyaltyhub.commons.events.PointsDebitRejected;
import com.loyaltyhub.commons.events.RedemptionRejected;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

class NotificationComposerTest {

    private final NotificationComposer composer = new NotificationComposer();

    @Test
    void composesCreditMessageWithBrazilianFormatting() {
        PointsCredited event = PointsCredited.of("ana", "entry-1", "p-1", 1_500, 12_300,
                Instant.parse("2027-03-10T15:00:00Z"));

        Notification notification = composer.compose(event);

        assertThat(notification.getType()).isEqualTo(NotificationType.POINTS_CREDITED);
        assertThat(notification.getSourceEventId()).isEqualTo(event.eventId().toString());
        assertThat(notification.getTitle()).isEqualTo("Você ganhou 1.500 pontos!");
        assertThat(notification.getMessage()).contains("12.300 pontos").contains("10/03/2027");
    }

    @Test
    void explainsRejectionReason() {
        Notification notification = composer.compose(RedemptionRejected.of("r-1", "ana", "reward-1", "Fone",
                PointsDebitRejected.INSUFFICIENT_BALANCE));

        assertThat(notification.getTitle()).isEqualTo("Não foi possível resgatar Fone");
        assertThat(notification.getMessage()).contains("não tinha pontos suficientes");
    }
}
