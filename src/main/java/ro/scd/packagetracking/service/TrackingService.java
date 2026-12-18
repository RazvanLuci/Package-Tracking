package ro.scd.packagetracking.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ro.scd.packagetracking.dto.DeliveryInfo;
import ro.scd.packagetracking.dto.TrackingView;
import ro.scd.packagetracking.exception.NotFoundException;
import ro.scd.packagetracking.model.Parcel;
import ro.scd.packagetracking.repository.DeliveryRepository;
import ro.scd.packagetracking.repository.ParcelRepository;
import ro.scd.packagetracking.repository.TrackingEventRepository;

/** Public "where is my parcel" view: details + courier + timeline + progress. */
@Service
@RequiredArgsConstructor
public class TrackingService {

    private final ParcelRepository parcels;
    private final DeliveryRepository deliveries;
    private final TrackingEventRepository events;
    private final ParcelMapper mapper;

    @Transactional(readOnly = true)
    public TrackingView track(String trackingNumber) {
        Parcel p = parcels.findByTrackingNumber(trackingNumber.trim().toUpperCase())
                .orElseThrow(() -> new NotFoundException("Nu există niciun colet cu codul " + trackingNumber));
        DeliveryInfo info = deliveries.findFirstByParcelIdOrderByIdDesc(p.getId()).map(mapper::toInfo).orElse(null);
        return new TrackingView(
                mapper.toResponse(p),
                info,
                events.findByParcelIdOrderByOccurredAtAscIdAsc(p.getId()).stream().map(mapper::toDto).toList(),
                p.getStatus().progress());
    }
}
