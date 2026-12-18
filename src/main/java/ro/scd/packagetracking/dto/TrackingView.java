package ro.scd.packagetracking.dto;

import java.util.List;

/** Everything a customer needs to follow a parcel: details, courier, timeline and progress (0-100). */
public record TrackingView(
        ParcelResponse parcel,
        DeliveryInfo delivery,
        List<TrackingEventDto> timeline,
        int progress) {
}
