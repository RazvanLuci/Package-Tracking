package ro.scd.packagetracking;

import org.junit.jupiter.api.Test;
import ro.scd.packagetracking.model.ParcelStatus;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ParcelStatusTest {

    @Test
    void happyPathIsAllowed() {
        assertTrue(ParcelStatus.CREATED.canTransitionTo(ParcelStatus.ASSIGNED));
        assertTrue(ParcelStatus.ASSIGNED.canTransitionTo(ParcelStatus.IN_TRANSIT));
        assertTrue(ParcelStatus.IN_TRANSIT.canTransitionTo(ParcelStatus.OUT_FOR_DELIVERY));
        assertTrue(ParcelStatus.OUT_FOR_DELIVERY.canTransitionTo(ParcelStatus.DELIVERED));
    }

    @Test
    void skippingStepsIsRejected() {
        assertFalse(ParcelStatus.CREATED.canTransitionTo(ParcelStatus.DELIVERED));
        assertFalse(ParcelStatus.ASSIGNED.canTransitionTo(ParcelStatus.DELIVERED));
    }

    @Test
    void finalStatusesHaveNoNext() {
        assertTrue(ParcelStatus.DELIVERED.allowedNext().isEmpty());
        assertTrue(ParcelStatus.CANCELLED.allowedNext().isEmpty());
    }

    @Test
    void failedDeliveryCanBeRescheduled() {
        assertTrue(ParcelStatus.FAILED.canTransitionTo(ParcelStatus.ASSIGNED));
    }

    @Test
    void progressGrowsAlongTheHappyPath() {
        assertEquals(100, ParcelStatus.DELIVERED.progress());
        assertTrue(ParcelStatus.IN_TRANSIT.progress() > ParcelStatus.ASSIGNED.progress());
    }
}
