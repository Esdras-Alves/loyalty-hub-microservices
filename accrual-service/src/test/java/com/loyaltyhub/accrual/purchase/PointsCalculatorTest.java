package com.loyaltyhub.accrual.purchase;

import com.loyaltyhub.accrual.partner.PartnerRule;
import com.loyaltyhub.commons.web.BusinessRuleException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PointsCalculatorTest {

    private final PointsCalculator calculator = new PointsCalculator();

    @ParameterizedTest(name = "R$ {0} x {1} pts/R$ (mínimo R$ {2}) = {3} pontos")
    @CsvSource({
            "100.00, 2.0, 0,     200",
            "10.99,  1.0, 0,     10",
            "99.99,  0.5, 50.00, 49",
            "49.99,  0.5, 50.00, 0",
            "50.00,  0.5, 50.00, 25"
    })
    void calculatesPointsRoundingDown(String amount, String perUnit, String minimum, long expected) {
        PartnerRule rule = new PartnerRule("p", "Partner", new BigDecimal(perUnit), new BigDecimal(minimum), true);

        assertThat(calculator.calculate(rule, new BigDecimal(amount))).isEqualTo(expected);
    }

    @Test
    void rejectsInactivePartner() {
        PartnerRule rule = new PartnerRule("p", "Partner", BigDecimal.ONE, BigDecimal.ZERO, false);

        assertThatThrownBy(() -> calculator.calculate(rule, BigDecimal.TEN))
                .isInstanceOf(BusinessRuleException.class)
                .extracting("code").isEqualTo("PARTNER_INACTIVE");
    }
}
