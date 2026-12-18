package ro.scd.packagetracking.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ro.scd.packagetracking.model.TrackingEvent;

import java.util.List;

public interface TrackingEventRepository extends JpaRepository<TrackingEvent, Long> {

    List<TrackingEvent> findByParcelIdOrderByOccurredAtAscIdAsc(Long parcelId);
}
