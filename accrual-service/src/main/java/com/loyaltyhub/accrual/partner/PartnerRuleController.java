package com.loyaltyhub.accrual.partner;

import com.loyaltyhub.commons.web.ResourceNotFoundException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api/v1/partners")
@Tag(name = "Parceiros", description = "Regras de acúmulo por parceiro")
public class PartnerRuleController {

    private final PartnerRuleRepository repository;

    public PartnerRuleController(PartnerRuleRepository repository) {
        this.repository = repository;
    }

    @GetMapping
    @Operation(summary = "Lista as regras de acúmulo")
    public List<PartnerRule> list() {
        return repository.findAll();
    }

    @GetMapping("/{partnerId}")
    @Operation(summary = "Consulta a regra de um parceiro")
    public PartnerRule get(@PathVariable String partnerId) {
        return repository.findById(partnerId)
                .orElseThrow(() -> new ResourceNotFoundException("Parceiro", partnerId));
    }

    @PutMapping("/{partnerId}")
    @PreAuthorize("hasRole('admin')")
    @Operation(summary = "Cria ou atualiza a regra de um parceiro")
    public PartnerRule upsert(@PathVariable String partnerId, @Valid @RequestBody PartnerRuleRequest request) {
        PartnerRule rule = repository.findById(partnerId)
                .map(existing -> {
                    existing.update(request.name(), request.pointsPerCurrencyUnit(), request.minimumAmount(), request.active());
                    return existing;
                })
                .orElseGet(() -> new PartnerRule(partnerId, request.name(), request.pointsPerCurrencyUnit(),
                        request.minimumAmount(), request.active()));
        return repository.save(rule);
    }

    public record PartnerRuleRequest(
            @NotBlank String name,
            @NotNull @DecimalMin("0.0") BigDecimal pointsPerCurrencyUnit,
            @NotNull @DecimalMin("0.0") BigDecimal minimumAmount,
            boolean active
    ) {
    }
}
