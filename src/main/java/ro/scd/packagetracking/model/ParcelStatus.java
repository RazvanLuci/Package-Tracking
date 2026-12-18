package ro.scd.packagetracking.model;

import java.util.EnumSet;
import java.util.Set;

/**
 * Life cycle of a parcel. Transitions are validated on the server so the data always stays consistent.
 *
 * CREATED -> ASSIGNED -> IN_TRANSIT -> OUT_FOR_DELIVERY -> DELIVERED
 *                                                       \-> FAILED -> ASSIGNED (re-scheduled)
 * CREATED / ASSIGNED / FAILED -> CANCELLED
 */
public enum ParcelStatus {
    CREATED,
    ASSIGNED,
    IN_TRANSIT,
    OUT_FOR_DELIVERY,
    DELIVERED,
    FAILED,
    CANCELLED;

    public Set<ParcelStatus> allowedNext() {
        switch (this) {
            case CREATED:
                return EnumSet.of(ASSIGNED, CANCELLED);
            case ASSIGNED:
                return EnumSet.of(IN_TRANSIT, CANCELLED);
            case IN_TRANSIT:
                return EnumSet.of(OUT_FOR_DELIVERY);
            case OUT_FOR_DELIVERY:
                return EnumSet.of(DELIVERED, FAILED);
            case FAILED:
                return EnumSet.of(ASSIGNED, CANCELLED);
            default:
                return EnumSet.noneOf(ParcelStatus.class);
        }
    }

    public boolean canTransitionTo(ParcelStatus next) {
        return allowedNext().contains(next);
    }

    /** A parcel that is neither delivered nor cancelled can still become overdue. */
    public boolean isOpen() {
        return this != DELIVERED && this != CANCELLED;
    }

    /** Rough progress used by the tracking page / progress bars. */
    public int progress() {
        switch (this) {
            case CREATED:
                return 10;
            case ASSIGNED:
                return 30;
            case IN_TRANSIT:
                return 55;
            case OUT_FOR_DELIVERY:
            case FAILED:
                return 80;
            case DELIVERED:
                return 100;
            default:
                return 0;
        }
    }
}
