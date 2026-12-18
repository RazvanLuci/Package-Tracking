package ro.scd.packagetracking.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import ro.scd.packagetracking.dto.DeliveryInfo;
import ro.scd.packagetracking.dto.DeliveryResponse;
import ro.scd.packagetracking.dto.NotificationDto;
import ro.scd.packagetracking.dto.ParcelResponse;
import ro.scd.packagetracking.dto.PaymentResponse;
import ro.scd.packagetracking.dto.TrackingEventDto;
import ro.scd.packagetracking.model.Delivery;
import ro.scd.packagetracking.model.Notification;
import ro.scd.packagetracking.model.Parcel;
import ro.scd.packagetracking.model.Payment;
import ro.scd.packagetracking.model.TrackingEvent;
import ro.scd.packagetracking.repository.DeliveryRepository;
import ro.scd.packagetracking.repository.PaymentRepository;

import java.time.LocalDate;

/**
 * Converts entities to DTOs. Must be called inside a transaction because it touches lazy relations.
 */
@Component
@RequiredArgsConstructor
public class ParcelMapper {

    private final DeliveryRepository deliveries;
    private final PaymentRepository payments;

    public ParcelResponse toResponse(Parcel p) {
        Delivery d = deliveries.findFirstByParcelIdOrderByIdDesc(p.getId()).orElse(null);
        boolean overdue = p.getStatus().isOpen()
                && p.getExpectedDelivery() != null
                && p.getExpectedDelivery().isBefore(LocalDate.now());
        return new ParcelResponse(
                p.getId(),
                p.getTrackingNumber(),
                p.getDescription(),
                p.getWeightKg(),
                p.getStatus(),
                p.getPrice(),
                p.getDestinationAddress(),
                p.getDestinationCity(),
                p.getCreatedAt(),
                p.getDeliveredAt(),
                p.getExpectedDelivery(),
                p.getSender().getId(),
                p.getSender().getName(),
                p.getRecipient().getId(),
                p.getRecipient().getName(),
                p.getOriginWarehouse().getId(),
                p.getOriginWarehouse().getName(),
                d != null ? d.getCourier().getId() : null,
                d != null ? d.getCourier().getName() : null,
                d != null ? d.getVehicle().getPlateNumber() : null,
                payments.existsByParcelId(p.getId()),
                overdue);
    }

    public TrackingEventDto toDto(TrackingEvent e) {
        return new TrackingEventDto(e.getId(), e.getStatus(), e.getLocation(), e.getNote(), e.getOccurredAt());
    }

    public DeliveryInfo toInfo(Delivery d) {
        return new DeliveryInfo(
                d.getCourier().getName(),
                d.getCourier().getPhone(),
                d.getVehicle().getPlateNumber(),
                d.getScheduledAt(),
                d.getStatus());
    }

    public DeliveryResponse toDto(Delivery d) {
        return new DeliveryResponse(
                d.getId(),
                d.getParcel().getId(),
                d.getParcel().getTrackingNumber(),
                d.getCourier().getId(),
                d.getCourier().getName(),
                d.getVehicle().getId(),
                d.getVehicle().getPlateNumber(),
                d.getScheduledAt(),
                d.getCompletedAt(),
                d.getStatus());
    }

    public NotificationDto toDto(Notification n) {
        return new NotificationDto(
                n.getId(),
                n.getCustomer().getId(),
                n.getParcel().getId(),
                n.getParcel().getTrackingNumber(),
                n.getType(),
                n.getMessage(),
                n.getCreatedAt(),
                n.isSeen());
    }

    public PaymentResponse toDto(Payment p) {
        return new PaymentResponse(
                p.getId(),
                p.getParcel().getId(),
                p.getParcel().getTrackingNumber(),
                p.getAmount(),
                p.getMethod(),
                p.getPaidAt());
    }
}
