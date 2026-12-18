package ro.scd.packagetracking.dto;

import java.util.List;

public record CourierWorkload(
        Long courierId,
        String courierName,
        long activeDeliveries,
        long completedDeliveries,
        long failedDeliveries,
        double activeWeightKg,
        List<ParcelResponse> activeParcels) {
}
