package ro.scd.packagetracking.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.scd.packagetracking.dto.CourierWorkload;
import ro.scd.packagetracking.dto.DeliveryResponse;
import ro.scd.packagetracking.exception.NotFoundException;
import ro.scd.packagetracking.model.Courier;
import ro.scd.packagetracking.model.Delivery;
import ro.scd.packagetracking.model.DeliveryStatus;
import ro.scd.packagetracking.repository.CourierRepository;
import ro.scd.packagetracking.repository.DeliveryRepository;

import java.util.List;

@Service
@RequiredArgsConstructor
public class DeliveryService {

    private final DeliveryRepository deliveries;
    private final CourierRepository couriers;
    private final ParcelMapper mapper;

    @Transactional(readOnly = true)
    public List<DeliveryResponse> list(DeliveryStatus status, Long courierId) {
        List<DeliveryStatus> statuses = status != null ? List.of(status) : List.of(DeliveryStatus.values());
        return deliveries.filter(courierId != null ? courierId : 0L, statuses).stream().map(mapper::toDto).toList();
    }

    @Transactional(readOnly = true)
    public DeliveryResponse get(Long id) {
        return mapper.toDto(deliveries.findById(id)
                .orElseThrow(() -> new NotFoundException("Livrarea " + id + " nu există")));
    }

    /** Complex operation: everything a courier has to do now, with the total load in kg. */
    @Transactional(readOnly = true)
    public CourierWorkload workload(Long courierId) {
        Courier c = couriers.findById(courierId)
                .orElseThrow(() -> new NotFoundException("Curierul " + courierId + " nu există"));
        List<Delivery> active = deliveries.findByCourierIdAndStatusIn(courierId, DeliveryStatus.ACTIVE);
        double weight = active.stream().mapToDouble(d -> d.getParcel().getWeightKg()).sum();
        return new CourierWorkload(
                c.getId(),
                c.getName(),
                active.size(),
                deliveries.countByCourierIdAndStatus(courierId, DeliveryStatus.COMPLETED),
                deliveries.countByCourierIdAndStatus(courierId, DeliveryStatus.FAILED),
                Math.round(weight * 100.0) / 100.0,
                active.stream().map(d -> mapper.toResponse(d.getParcel())).toList());
    }
}
