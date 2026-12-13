package com.loyaltyhub.accrual.purchase;

import com.loyaltyhub.accrual.partner.PartnerRule;
import com.loyaltyhub.accrual.partner.PartnerRuleRepository;
import com.loyaltyhub.commons.events.PurchaseRegistered;
import com.loyaltyhub.commons.outbox.OutboxEventPublisher;
import com.loyaltyhub.commons.web.ResourceNotFoundException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PurchaseServiceTest {

    @Mock
    private PurchaseRepository purchases;
    @Mock
    private PartnerRuleRepository partnerRules;
    @Spy
    private PointsCalculator calculator;
    @Mock
    private OutboxEventPublisher events;
    @InjectMocks
    private PurchaseService service;

    private final RegisterPurchaseCommand command =
            new RegisterPurchaseCommand("sky-airlines", "order-1", "customer-1", new BigDecimal("150.00"), "BRL");

    @Test
    void registersPurchaseAndPublishesEvent() {
        when(purchases.findByPartnerIdAndExternalId("sky-airlines", "order-1")).thenReturn(Optional.empty());
        when(partnerRules.findById("sky-airlines")).thenReturn(Optional.of(
                new PartnerRule("sky-airlines", "Sky", new BigDecimal("2.0"), BigDecimal.ZERO, true)));
        when(purchases.save(any(Purchase.class))).thenAnswer(invocation -> invocation.getArgument(0));

        var result = service.register(command);

        assertThat(result.created()).isTrue();
        assertThat(result.purchase().getPoints()).isEqualTo(300);
        ArgumentCaptor<PurchaseRegistered> event = ArgumentCaptor.forClass(PurchaseRegistered.class);
        verify(events).publish(event.capture());
        assertThat(event.getValue().customerId()).isEqualTo("customer-1");
        assertThat(event.getValue().points()).isEqualTo(300);
    }

    @Test
    void returnsExistingPurchaseOnReplayWithoutPublishing() {
        Purchase existing = new Purchase("sky-airlines", "order-1", "customer-1", new BigDecimal("150.00"), "BRL", 300);
        when(purchases.findByPartnerIdAndExternalId("sky-airlines", "order-1")).thenReturn(Optional.of(existing));

        var result = service.register(command);

        assertThat(result.created()).isFalse();
        assertThat(result.purchase()).isSameAs(existing);
        verify(purchases, never()).save(any());
        verify(events, never()).publish(any());
    }

    @Test
    void doesNotPublishWhenPurchaseEarnsNoPoints() {
        when(purchases.findByPartnerIdAndExternalId("sky-airlines", "order-1")).thenReturn(Optional.empty());
        when(partnerRules.findById("sky-airlines")).thenReturn(Optional.of(
                new PartnerRule("sky-airlines", "Sky", BigDecimal.ONE, new BigDecimal("500.00"), true)));
        when(purchases.save(any(Purchase.class))).thenAnswer(invocation -> invocation.getArgument(0));

        var result = service.register(command);

        assertThat(result.purchase().getPoints()).isZero();
        verify(events, never()).publish(any());
    }

    @Test
    void failsForUnknownPartner() {
        when(purchases.findByPartnerIdAndExternalId("sky-airlines", "order-1")).thenReturn(Optional.empty());
        when(partnerRules.findById("sky-airlines")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.register(command)).isInstanceOf(ResourceNotFoundException.class);
    }
}
