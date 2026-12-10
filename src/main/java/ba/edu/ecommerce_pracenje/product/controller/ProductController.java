
package ba.edu.ecommerce_pracenje.product.controller;

import ba.edu.ecommerce_pracenje.auth.entity.UserRole;
import ba.edu.ecommerce_pracenje.auth.service.AuthService;
import ba.edu.ecommerce_pracenje.product.dto.CreateProductRequest;
import ba.edu.ecommerce_pracenje.product.dto.ProductResponse;
import ba.edu.ecommerce_pracenje.product.service.ProductService;
import jakarta.validation.Valid;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/products")
public class ProductController {

    private final ProductService productService;
    private final AuthService auth;

    public ProductController(ProductService productService, AuthService auth) {
        this.productService = productService;
        this.auth = auth;
    }

    @GetMapping
    public ResponseEntity<List<ProductResponse>> getAllProducts() {
        return ResponseEntity.ok(productService.getAllProducts());
    }

    @GetMapping("/active")
    public ResponseEntity<List<ProductResponse>> getActiveProducts() {
        return ResponseEntity.ok(productService.getActiveProducts());
    }

    @GetMapping("/search")
    public ResponseEntity<List<ProductResponse>> searchProducts(
            @RequestParam String name) {

        return ResponseEntity.ok(productService.searchProducts(name));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ProductResponse> getProductById(
            @PathVariable Long id) {

        return ResponseEntity.ok(productService.getProductById(id));
    }

    @PostMapping
    public ResponseEntity<ProductResponse> createProduct(
            @Valid @RequestBody CreateProductRequest request,
            HttpServletRequest servletRequest) {
        auth.requireRole(servletRequest, UserRole.ADMIN);

        ProductResponse response = productService.createProduct(request);

        return ResponseEntity.status(201).body(response);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteProduct(@PathVariable Long id, HttpServletRequest request) {
        auth.requireRole(request, UserRole.ADMIN);

        productService.deleteProduct(id);

        return ResponseEntity.noContent().build();
    }
}
