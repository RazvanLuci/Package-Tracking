package ro.scd.packagetracking.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ro.scd.packagetracking.model.Warehouse;

public interface WarehouseRepository extends JpaRepository<Warehouse, Long> {
}
