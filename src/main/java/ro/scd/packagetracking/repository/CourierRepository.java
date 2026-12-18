package ro.scd.packagetracking.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ro.scd.packagetracking.model.Courier;
import ro.scd.packagetracking.model.CourierStatus;

import java.util.List;

public interface CourierRepository extends JpaRepository<Courier, Long> {

    List<Courier> findByStatus(CourierStatus status);
}
