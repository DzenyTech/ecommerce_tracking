package ba.edu.ecommerce_pracenje.shipment.repository;
import ba.edu.ecommerce_pracenje.shipment.entity.Shipment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.util.List;
import java.util.Optional;

public interface ShipmentRepository extends JpaRepository<Shipment, Long> {
    List<Shipment> findByOrder_Id(Long orderId);
    Optional<Shipment> findByTrackingCodeIgnoreCase(String trackingCode);
    Optional<Shipment> findByEasyPostShipmentId(String easyPostShipmentId);
    Optional<Shipment> findByTrackerId(String trackerId);
    Optional<Shipment> findFirstByTrackingCodeIgnoreCase(String trackingCode);
    List<Shipment> findByOrder_IdAndIsReturnFalse(Long orderId);
    List<Shipment> findAllByIsReturnFalseAndTrackingCodeIsNotNullOrderByIdDesc();

    @Query("select count(s) from Shipment s where upper(s.status) = 'IN_TRANSIT' and s.isReturn = false")
    long countInTransitShipments();

    @Query("select count(s) from Shipment s where upper(s.status) = 'DELIVERED' and s.isReturn = false")
    long countDeliveredShipments();
}
