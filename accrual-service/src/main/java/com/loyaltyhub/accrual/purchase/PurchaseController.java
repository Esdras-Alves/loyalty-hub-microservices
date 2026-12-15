package com.loyaltyhub.accrual.purchase;

import com.loyaltyhub.commons.web.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PostAuthorize;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.math.BigDecimal;
import java.time.Instant;

@RestController
@RequestMapping("/api/v1/purchases")
@Tag(name = "Compras", description = "Registro de compras feitas nos parceiros")
public class PurchaseController {

    private final PurchaseService service;

    public PurchaseController(PurchaseService service) {
        this.service = service;
    }

    @PostMapping
    @PreAuthorize("@access.canActAsPartner(#request.partnerId())")
    @Operation(summary = "Registra uma compra (idempotente por partnerId + externalId)",
            description = "Retorna 201 na primeira chamada e 200 com a compra original em reenvios. "
                    + "Um parceiro só registra compras com o próprio partnerId (claim partner_id).")
    public ResponseEntity<PurchaseResponse> register(@Valid @RequestBody RegisterPurchaseRequest request) {
        var result = service.register(new RegisterPurchaseCommand(request.partnerId(), request.externalId(),
                request.customerId(), request.amount(), request.currency()));
        PurchaseResponse body = PurchaseResponse.from(result.purchase());
        if (!result.created()) {
            return ResponseEntity.ok(body);
        }
        var location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}")
                .buildAndExpand(body.id()).toUri();
        return ResponseEntity.created(location).body(body);
    }

    @GetMapping("/{id}")
    @PostAuthorize("@access.isSelfOrAdmin(returnObject.customerId()) or @access.canActAsPartner(returnObject.partnerId())")
    @Operation(summary = "Consulta uma compra")
    public PurchaseResponse get(@PathVariable String id) {
        return PurchaseResponse.from(service.get(id));
    }

    @GetMapping
    @PreAuthorize("@access.isSelfOrAdmin(#customerId)")
    @Operation(summary = "Lista as compras de um cliente")
    public PageResponse<PurchaseResponse> listByCustomer(@RequestParam String customerId,
                                                         @RequestParam(defaultValue = "0") @Min(0) int page,
                                                         @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return PageResponse.of(service.listByCustomer(customerId, PageRequest.of(page, size)), PurchaseResponse::from);
    }

    public record RegisterPurchaseRequest(
            @NotBlank String partnerId,
            @NotBlank String externalId,
            @NotBlank String customerId,
            @NotNull @DecimalMin(value = "0.01") @Digits(integer = 12, fraction = 2) BigDecimal amount,
            @NotBlank @Pattern(regexp = "[A-Z]{3}", message = "deve ser um código ISO 4217, ex.: BRL") String currency
    ) {
    }

    public record PurchaseResponse(String id, String partnerId, String externalId, String customerId,
                                   BigDecimal amount, String currency, long points, Instant createdAt) {

        static PurchaseResponse from(Purchase p) {
            return new PurchaseResponse(p.getId(), p.getPartnerId(), p.getExternalId(), p.getCustomerId(),
                    p.getAmount(), p.getCurrency(), p.getPoints(), p.getCreatedAt());
        }
    }
}
