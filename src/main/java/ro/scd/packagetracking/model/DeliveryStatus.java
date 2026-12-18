package ro.scd.packagetracking.model;

import java.util.List;

public enum DeliveryStatus {
    SCHEDULED,
    IN_PROGRESS,
    COMPLETED,
    FAILED,
    CANCELLED;

    /** Deliveries that still occupy a courier and a vehicle. */
    public static final List<DeliveryStatus> ACTIVE = List.of(SCHEDULED, IN_PROGRESS);
}
