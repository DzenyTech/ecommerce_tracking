package ba.edu.ecommerce_pracenje.product.service;

import ba.edu.ecommerce_pracenje.product.dto.CreateProductRequest;
import ba.edu.ecommerce_pracenje.product.entity.Product;
import ba.edu.ecommerce_pracenje.product.repository.ProductRepository;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ProductServiceTest {
    @Test
    void createsProductsWithParcelDefaultsForCustomerOrderForms() {
        ProductRepository products = mock(ProductRepository.class);
        when(products.save(any(Product.class))).thenAnswer(invocation -> invocation.getArgument(0));
        ProductService service = new ProductService(products);

        CreateProductRequest request = new CreateProductRequest();
        request.setName("Test product");
        request.setPrice(new BigDecimal("19.99"));
        request.setDefaultWeightOunces(new BigDecimal("16"));
        request.setDefaultLengthInches(new BigDecimal("10"));
        request.setDefaultWidthInches(new BigDecimal("8"));
        request.setDefaultHeightInches(new BigDecimal("4"));

        var product = service.createProduct(request);

        assertEquals(new BigDecimal("16"), product.getDefaultWeightOunces());
        assertEquals(new BigDecimal("10"), product.getDefaultLengthInches());
        assertEquals(new BigDecimal("8"), product.getDefaultWidthInches());
        assertEquals(new BigDecimal("4"), product.getDefaultHeightInches());
    }
}
