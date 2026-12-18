package ro.scd.packagetracking.dto;

import ro.scd.packagetracking.model.NotificationType;
import ro.scd.packagetracking.model.ParcelStatus;

import java.time.LocalDateTime;

/** Global feed pushed over WebSocket on /topic/parcels. */
public record ParcelEventMessage(
        Long parcelId,
        String trackingNumber,
        ParcelStatus status,
        NotificationType type,
        String message,
        LocalDateTime timestamp) {
}
