package ro.scd.packagetracking.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.time.LocalDate;

public record ParcelRequest(
        @NotBlank String description,
        @NotNull @Positive Double weightKg,
        @NotNull Long senderId,
        @NotNull Long recipientId,
        @NotNull Long originWarehouseId,
        @NotBlank String destinationAddress,
        @NotBlank String destinationCity,
        LocalDate expectedDelivery) {
}
