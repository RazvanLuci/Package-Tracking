package ro.scd.packagetracking.dto;

import ro.scd.packagetracking.model.PaymentMethod;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record PaymentResponse(
        Long id,
        Long parcelId,
        String trackingNumber,
        BigDecimal amount,
        PaymentMethod method,
        LocalDateTime paidAt) {
}
