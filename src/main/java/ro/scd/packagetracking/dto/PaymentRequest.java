package ro.scd.packagetracking.dto;

import jakarta.validation.constraints.NotNull;
import ro.scd.packagetracking.model.PaymentMethod;

import java.math.BigDecimal;

/** The amount is optional; when present it must match the price of the parcel. */
public record PaymentRequest(@NotNull PaymentMethod method, BigDecimal amount) {
}
