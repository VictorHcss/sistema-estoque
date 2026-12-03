package br.com.estoque.api;

import jakarta.validation.constraints.*;
import java.time.*;
import java.util.*;

public final class ApiModels {
    private ApiModels() {
    }

    public record CreateProduct(@NotBlank @Size(max = 60) String sku, @NotBlank @Size(max = 160) String name) {
    }

    public record Product(long id, String sku, String name, int quantity) {
    }

    public record Inbound(@Positive long productId, @NotBlank @Size(max = 80) String lotCode, @Positive int quantity,
            @NotNull Instant receivedAt, LocalDate expiresOn, @NotBlank @Size(max = 240) String reason) {
    }

    public record Outbound(@Positive long productId, @Positive int quantity, @NotBlank @Size(max = 240) String reason) {
    }

    public record LotQuantity(long lotId, String lotCode, int quantity) {
    }

    public record Movement(long id, long productId, Long lotId, String lotCode, String type, int quantity,
            String reason, Instant occurredAt) {
    }

    public record Operation(String operation, long productId, int quantity, List<LotQuantity> lots, boolean replayed) {
    }

    public record ApiError(String code, String message) {
    }
}