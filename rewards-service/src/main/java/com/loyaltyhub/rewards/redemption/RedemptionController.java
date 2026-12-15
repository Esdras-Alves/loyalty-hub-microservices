package com.loyaltyhub.rewards.redemption;

import com.loyaltyhub.commons.web.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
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

import java.time.Instant;

@RestController
@RequestMapping("/api/v1/redemptions")
@Tag(name = "Resgates", description = "Troca de pontos por recompensas")
public class RedemptionController {

    private final RedemptionService service;

    public RedemptionController(RedemptionService service) {
        this.service = service;
    }

    @PostMapping
    @PreAuthorize("@access.isSelfOrAdmin(#request.customerId())")
    @Operation(summary = "Solicita um resgate",
            description = "Processamento assíncrono: responde 202 com status PENDING. Consulte o Location para o resultado.")
    public ResponseEntity<RedemptionResponse> request(@Valid @RequestBody RedemptionRequest request) {
        Redemption redemption = service.request(request.customerId(), request.rewardId());
        var location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}")
                .buildAndExpand(redemption.getId()).toUri();
        return ResponseEntity.accepted().location(location).body(RedemptionResponse.from(redemption));
    }

    @GetMapping("/{id}")
    @PostAuthorize("@access.isSelfOrAdmin(returnObject.customerId())")
    @Operation(summary = "Consulta o status de um resgate")
    public RedemptionResponse get(@PathVariable String id) {
        return RedemptionResponse.from(service.find(id));
    }

    @GetMapping
    @PreAuthorize("@access.isSelfOrAdmin(#customerId)")
    @Operation(summary = "Lista os resgates de um cliente")
    public PageResponse<RedemptionResponse> listByCustomer(@RequestParam String customerId,
                                                           @RequestParam(defaultValue = "0") @Min(0) int page,
                                                           @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return PageResponse.of(service.listByCustomer(customerId, PageRequest.of(page, size)), RedemptionResponse::from);
    }

    public record RedemptionRequest(@NotBlank String customerId, @NotBlank String rewardId) {
    }

    public record RedemptionResponse(String id, String customerId, String rewardId, String rewardName, long points,
                                     RedemptionStatus status, String rejectionReason, Instant createdAt,
                                     Instant updatedAt) {

        static RedemptionResponse from(Redemption r) {
            return new RedemptionResponse(r.getId(), r.getCustomerId(), r.getRewardId(), r.getRewardName(),
                    r.getPoints(), r.getStatus(), r.getRejectionReason(), r.getCreatedAt(), r.getUpdatedAt());
        }
    }
}
