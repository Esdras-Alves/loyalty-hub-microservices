package com.loyaltyhub.accrual.purchase;

import com.loyaltyhub.accrual.partner.PartnerRule;
import com.loyaltyhub.commons.web.BusinessRuleException;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Regra de cálculo de pontos: valor x pontos por unidade, sempre arredondado para baixo.
 * Compras abaixo do mínimo do parceiro não pontuam.
 */
@Component
public class PointsCalculator {

    public long calculate(PartnerRule rule, BigDecimal amount) {
        if (!rule.isActive()) {
            throw new BusinessRuleException("PARTNER_INACTIVE",
                    "O parceiro %s não está ativo".formatted(rule.getPartnerId()));
        }
        if (amount.compareTo(rule.getMinimumAmount()) < 0) {
            return 0;
        }
        return amount.multiply(rule.getPointsPerCurrencyUnit())
                .setScale(0, RoundingMode.DOWN)
                .longValueExact();
    }
}
