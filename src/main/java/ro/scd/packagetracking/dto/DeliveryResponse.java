package ro.scd.packagetracking.dto;

import ro.scd.packagetracking.model.DeliveryStatus;

import java.time.LocalDateTime;

public record DeliveryResponse(
        Long id,
        Long parcelId,
        String trackingNumber,
        Long courierId,
        String courierName,
        Long vehicleId,
        String vehiclePlate,
        LocalDateTime scheduledAt,
        LocalDateTime completedAt,
        DeliveryStatus status) {
}
