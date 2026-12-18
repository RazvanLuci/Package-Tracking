package ro.scd.packagetracking.dto;

import ro.scd.packagetracking.model.ParcelStatus;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

public record StatsSummary(
        long totalParcels,
        long delivered,
        long overdue,
        long customers,
        long couriers,
        BigDecimal revenue,
        Double avgDeliveryHours,
        Map<ParcelStatus, Long> byStatus,
        List<NamedCount> courierLoad,
        List<NamedCount> parcelsPerWarehouse) {

    public record NamedCount(String name, long count) {
    }
}
