package ba.edu.ecommerce_pracenje.shipment.repository;
import ba.edu.ecommerce_pracenje.shipment.entity.TrackingEvent;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface TrackingEventRepository extends JpaRepository<TrackingEvent, Long> {
    List<TrackingEvent> findByShipment_IdOrderByEventDateAsc(Long shipmentId);
    boolean existsByEasyPostEventId(String id);
    Optional<TrackingEvent> findTopByShipment_IdOrderByEventDateDesc(Long shipmentId);
}
