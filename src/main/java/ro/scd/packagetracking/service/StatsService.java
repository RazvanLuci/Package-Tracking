package ro.scd.packagetracking.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.scd.packagetracking.dto.StatsSummary;
import ro.scd.packagetracking.dto.StatsSummary.NamedCount;
import ro.scd.packagetracking.model.DeliveryStatus;
import ro.scd.packagetracking.model.Parcel;
import ro.scd.packagetracking.model.ParcelStatus;
import ro.scd.packagetracking.repository.CourierRepository;
import ro.scd.packagetracking.repository.CustomerRepository;
import ro.scd.packagetracking.repository.DeliveryRepository;
import ro.scd.packagetracking.repository.ParcelRepository;
import ro.scd.packagetracking.repository.PaymentRepository;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class StatsService {

    private final ParcelRepository parcels;
    private final CustomerRepository customers;
    private final CourierRepository couriers;
    private final DeliveryRepository deliveries;
    private final PaymentRepository payments;

    @Transactional(readOnly = true)
    public StatsSummary summary() {
        Map<ParcelStatus, Long> byStatus = new EnumMap<>(ParcelStatus.class);
        for (ParcelStatus s : ParcelStatus.values()) {
            byStatus.put(s, 0L);
        }
        for (Object[] row : parcels.countGroupedByStatus()) {
            byStatus.put((ParcelStatus) row[0], (Long) row[1]);
        }

        List<Parcel> delivered = parcels.findByStatus(ParcelStatus.DELIVERED);
        Double avgHours = delivered.isEmpty() ? null : round1(delivered.stream()
                .filter(p -> p.getDeliveredAt() != null)
                .mapToDouble(p -> Duration.between(p.getCreatedAt(), p.getDeliveredAt()).toMinutes() / 60.0)
                .average().orElse(0));

        List<NamedCount> courierLoad = deliveries.activeLoadPerCourier(DeliveryStatus.ACTIVE).stream()
                .map(r -> new NamedCount((String) r[1], (Long) r[2])).toList();
        List<NamedCount> perWarehouse = parcels.countPerWarehouse().stream()
                .map(r -> new NamedCount((String) r[0], (Long) r[1])).toList();
        BigDecimal revenue = payments.totalRevenue();

        return new StatsSummary(
                parcels.count(),
                byStatus.get(ParcelStatus.DELIVERED),
                parcels.findOverdue(LocalDate.now(), EnumSet.of(ParcelStatus.DELIVERED, ParcelStatus.CANCELLED)).size(),
                customers.count(),
                couriers.count(),
                revenue != null ? revenue : BigDecimal.ZERO,
                avgHours,
                byStatus,
                courierLoad,
                perWarehouse);
    }

    private static double round1(double v) {
        return Math.round(v * 10.0) / 10.0;
    }
}
