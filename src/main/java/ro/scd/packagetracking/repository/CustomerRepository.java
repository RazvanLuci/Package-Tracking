package ro.scd.packagetracking.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ro.scd.packagetracking.model.Customer;

public interface CustomerRepository extends JpaRepository<Customer, Long> {
}
