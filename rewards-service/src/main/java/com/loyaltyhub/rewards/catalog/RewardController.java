package com.loyaltyhub.rewards.catalog;

import com.loyaltyhub.commons.web.ResourceNotFoundException;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/rewards")
@Tag(name = "Catálogo", description = "Recompensas disponíveis para resgate")
public class RewardController {

    private final RewardRepository repository;

    public RewardController(RewardRepository repository) {
        this.repository = repository;
    }

    @GetMapping
    @Operation(summary = "Lista as recompensas ativas, da mais barata para a mais cara")
    public List<Reward> list() {
        return repository.findByActiveTrueOrderByPointsCostAsc();
    }

    @GetMapping("/{id}")
    @Operation(summary = "Detalhe de uma recompensa")
    public Reward get(@PathVariable String id) {
        return repository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Recompensa", id));
    }

    @PostMapping
    @PreAuthorize("hasRole('admin')")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Cadastra uma recompensa")
    public Reward create(@Valid @RequestBody CreateRewardRequest request) {
        return repository.save(new Reward(request.sku(), request.name(), request.description(),
                request.pointsCost(), request.stock(), request.imageUrl()));
    }

    public record CreateRewardRequest(
            @NotBlank @Size(max = 40) String sku,
            @NotBlank @Size(max = 120) String name,
            @Size(max = 1000) String description,
            @Min(1) long pointsCost,
            @Min(0) int stock,
            String imageUrl
    ) {
    }
}
