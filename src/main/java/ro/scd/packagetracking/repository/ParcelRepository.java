package ro.scd.packagetracking.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ro.scd.packagetracking.model.Parcel;
import ro.scd.packagetracking.model.ParcelStatus;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ParcelRepository extends JpaRepository<Parcel, Long> {

    Optional<Parcel> findByTrackingNumber(String trackingNumber);

    boolean existsByTrackingNumber(String trackingNumber);

    List<Parcel> findByStatus(ParcelStatus status);

    /**
     * CUSTOM QUERY #1 - multi-criteria filter. The service replaces "missing" filters with neutral
     * values (all statuses, "%" for the city, 0 for the customer, a very wide date range) so the
     * query never has to bind NULL parameters.
     */
    @Query("""
            select p from Parcel p
            where p.status in :statuses
              and lower(p.destinationCity) like :cityPattern
              and (:customerId = 0L or p.sender.id = :customerId or p.recipient.id = :customerId)
              and p.createdAt >= :fromDate
              and p.createdAt < :toDate
            order by p.createdAt desc
            """)
    List<Parcel> search(@Param("statuses") Collection<ParcelStatus> statuses,
                        @Param("cityPattern") String cityPattern,
                        @Param("customerId") Long customerId,
                        @Param("fromDate") LocalDateTime fromDate,
                        @Param("toDate") LocalDateTime toDate);

    /** CUSTOM QUERY #2 - parcels that should already have been delivered. */
    @Query("""
            select p from Parcel p
            where p.expectedDelivery < :today
              and p.status not in :closedStatuses
            order by p.expectedDelivery asc
            """)
    List<Parcel> findOverdue(@Param("today") LocalDate today,
                             @Param("closedStatuses") Collection<ParcelStatus> closedStatuses);

    /** CUSTOM QUERY #3 - all parcels where the customer is sender or recipient. */
    @Query("""
            select p from Parcel p
            where p.sender.id = :customerId or p.recipient.id = :customerId
            order by p.createdAt desc
            """)
    List<Parcel> findForCustomer(@Param("customerId") Long customerId);

    /** CUSTOM QUERY #4 - aggregate for the dashboard: [status, count]. */
    @Query("select p.status, count(p) from Parcel p group by p.status")
    List<Object[]> countGroupedByStatus();

    /** CUSTOM QUERY #5 - aggregate for the dashboard: [warehouse name, count]. */
    @Query("""
            select w.name, count(p) from Parcel p join p.originWarehouse w
            group by w.name
            order by count(p) desc
            """)
    List<Object[]> countPerWarehouse();
}
