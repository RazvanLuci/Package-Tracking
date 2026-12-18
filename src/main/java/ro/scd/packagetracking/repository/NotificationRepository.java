package ro.scd.packagetracking.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ro.scd.packagetracking.model.Notification;
import ro.scd.packagetracking.model.NotificationType;

import java.util.List;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    List<Notification> findByCustomerIdOrderByCreatedAtDescIdDesc(Long customerId);

    List<Notification> findTop50ByOrderByCreatedAtDescIdDesc();

    boolean existsByParcelIdAndType(Long parcelId, NotificationType type);
}
