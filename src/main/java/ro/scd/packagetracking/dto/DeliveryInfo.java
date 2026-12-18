package ro.scd.packagetracking.dto;

import ro.scd.packagetracking.model.DeliveryStatus;

import java.time.LocalDateTime;

public record DeliveryInfo(
        String courierName,
        String courierPhone,
        String vehiclePlate,
        LocalDateTime scheduledAt,
        DeliveryStatus status) {
}
