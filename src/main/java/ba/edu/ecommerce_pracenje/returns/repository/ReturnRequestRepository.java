package ba.edu.ecommerce_pracenje.returns.repository;

import ba.edu.ecommerce_pracenje.returns.entity.ReturnRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.repository.query.Param;
import org.springframework.data.jpa.repository.Query;

import jakarta.persistence.LockModeType;
import java.util.List;
import java.util.Optional;

public interface ReturnRequestRepository extends JpaRepository<ReturnRequest, Long> {
    List<ReturnRequest> findAllByOrderByRequestedAtDesc();
    List<ReturnRequest> findByCustomer_IdOrderByRequestedAtDesc(Long customerId);
    List<ReturnRequest> findByOrder_IdOrderByRequestedAtDesc(Long orderId);
    Optional<ReturnRequest> findByReturnShipment_Id(Long shipmentId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from ReturnRequest r where r.id = :id")
    Optional<ReturnRequest> findByIdForUpdate(@Param("id") Long id);

    @Query("select count(r) from ReturnRequest r where upper(r.status) in ('REQUESTED', 'PENDING', 'APPROVED')")
    long countActiveRequests();
}
