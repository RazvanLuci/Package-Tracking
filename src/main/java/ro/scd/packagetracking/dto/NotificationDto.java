package ro.scd.packagetracking.dto;

import ro.scd.packagetracking.model.NotificationType;

import java.time.LocalDateTime;

/** Sent both by the REST API and over WebSocket (/topic/customers/{id}). */
public record NotificationDto(
        Long id,
        Long customerId,
        Long parcelId,
        String trackingNumber,
        NotificationType type,
        String message,
        LocalDateTime createdAt,
        boolean seen) {
}
