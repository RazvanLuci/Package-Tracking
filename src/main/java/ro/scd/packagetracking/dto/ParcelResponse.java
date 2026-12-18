package ro.scd.packagetracking.dto;

import ro.scd.packagetracking.model.ParcelStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public record ParcelResponse(
        Long id,
        String trackingNumber,
        String description,
        double weightKg,
        ParcelStatus status,
        BigDecimal price,
        String destinationAddress,
        String destinationCity,
        LocalDateTime createdAt,
        LocalDateTime deliveredAt,
        LocalDate expectedDelivery,
        Long senderId,
        String senderName,
        Long recipientId,
        String recipientName,
        Long originWarehouseId,
        String originWarehouseName,
        Long courierId,
        String courierName,
        String vehiclePlate,
        boolean paid,
        boolean overdue) {
}
