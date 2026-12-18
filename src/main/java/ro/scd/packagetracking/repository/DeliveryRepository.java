package ro.scd.packagetracking.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ro.scd.packagetracking.model.Delivery;
import ro.scd.packagetracking.model.DeliveryStatus;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface DeliveryRepository extends JpaRepository<Delivery, Long> {

    Optional<Delivery> findFirstByParcelIdOrderByIdDesc(Long parcelId);

    long countByCourierIdAndStatusIn(Long courierId, Collection<DeliveryStatus> statuses);

    long countByCourierIdAndStatus(Long courierId, DeliveryStatus status);

    List<Delivery> findByCourierIdAndStatusIn(Long courierId, Collection<DeliveryStatus> statuses);

    /** Total weight currently loaded on a vehicle (null when the vehicle has no active delivery). */
    @Query("""
            select sum(p.weightKg) from Delivery d join d.parcel p
            where d.vehicle.id = :vehicleId and d.status in :statuses
            """)
    Double sumWeightForVehicle(@Param("vehicleId") Long vehicleId,
                               @Param("statuses") Collection<DeliveryStatus> statuses);

    /** Filter used by the deliveries list. Neutral values are provided by the service. */
    @Query("""
            select d from Delivery d
            where d.status in :statuses
              and (:courierId = 0L or d.courier.id = :courierId)
            order by d.id desc
            """)
    List<Delivery> filter(@Param("courierId") Long courierId,
                          @Param("statuses") Collection<DeliveryStatus> statuses);

    /** Dashboard: [courier id, courier name, number of active deliveries]. */
    @Query("""
            select c.id, c.name, count(d) from Delivery d join d.courier c
            where d.status in :statuses
            group by c.id, c.name
            order by count(d) desc
            """)
    List<Object[]> activeLoadPerCourier(@Param("statuses") Collection<DeliveryStatus> statuses);
}
