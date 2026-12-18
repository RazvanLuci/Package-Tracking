package ro.scd.packagetracking.dto;

import ro.scd.packagetracking.model.ParcelStatus;

import java.time.LocalDateTime;

public record TrackingEventDto(
        Long id,
        ParcelStatus status,
        String location,
        String note,
        LocalDateTime occurredAt) {
}
