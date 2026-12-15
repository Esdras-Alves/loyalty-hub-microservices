package com.loyaltyhub.ledger.api;

import com.loyaltyhub.commons.web.PageResponse;
import com.loyaltyhub.ledger.entry.EntryType;
import com.loyaltyhub.ledger.entry.LedgerEntry;
import com.loyaltyhub.ledger.entry.LedgerService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;

@RestController
@RequestMapping("/api/v1/accounts")
@Tag(name = "Contas", description = "Saldo e extrato de pontos")
public class AccountController {

    private final LedgerService ledgerService;

    public AccountController(LedgerService ledgerService) {
        this.ledgerService = ledgerService;
    }

    @GetMapping("/{customerId}")
    @PreAuthorize("@access.isSelfOrAdmin(#customerId)")
    @Operation(summary = "Saldo do cliente e pontos que vencem nos próximos 30 dias")
    public LedgerService.AccountSummary summary(@PathVariable String customerId) {
        return ledgerService.summary(customerId, Instant.now());
    }

    @GetMapping("/{customerId}/entries")
    @PreAuthorize("@access.isSelfOrAdmin(#customerId)")
    @Operation(summary = "Extrato do cliente, do lançamento mais recente para o mais antigo")
    public PageResponse<EntryResponse> statement(@PathVariable String customerId,
                                                 @RequestParam(defaultValue = "0") @Min(0) int page,
                                                 @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return PageResponse.of(ledgerService.statement(customerId, PageRequest.of(page, size)), EntryResponse::from);
    }

    public record EntryResponse(String id, EntryType type, long points, long remainingPoints,
                                Instant expiresAt, String sourceId, Instant createdAt) {

        static EntryResponse from(LedgerEntry e) {
            return new EntryResponse(e.getId(), e.getType(), e.getPoints(), e.getRemainingPoints(),
                    e.getExpiresAt(), e.getSourceId(), e.getCreatedAt());
        }
    }
}
