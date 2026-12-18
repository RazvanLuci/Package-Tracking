package ro.scd.packagetracking.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import ro.scd.packagetracking.model.Payment;

import java.math.BigDecimal;
import java.util.List;

public interface PaymentRepository extends JpaRepository<Payment, Long> {

    boolean existsByParcelId(Long parcelId);

    List<Payment> findAllByOrderByPaidAtDesc();

    /** Total revenue (null when there are no payments yet). */
    @Query("select sum(p.amount) from Payment p")
    BigDecimal totalRevenue();
}
