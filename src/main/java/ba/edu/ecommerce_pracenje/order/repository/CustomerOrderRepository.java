
package ba.edu.ecommerce_pracenje.order.repository;

import ba.edu.ecommerce_pracenje.order.entity.CustomerOrder;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface CustomerOrderRepository
        extends JpaRepository<CustomerOrder, Long> {
    List<CustomerOrder> findByCustomer_IdOrderByCreatedAtDesc(Long customerId);

    @Query("select count(o) from CustomerOrder o where upper(o.status) in ('PENDING', 'CREATED')")
    long countPendingOrders();
}
