package lk.ousl.flashsale.product.repository;

import lk.ousl.flashsale.product.model.Product;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProductRepository extends JpaRepository<Product, Long> {
}
