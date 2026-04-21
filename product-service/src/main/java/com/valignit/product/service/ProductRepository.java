package com.valignit.product.service;

import com.valignit.product.model.Product;
import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * In-memory product repository seeded with sample data.
 */
@Component
public class ProductRepository {

    private final ConcurrentHashMap<Long, Product> products = new ConcurrentHashMap<>();
    private final AtomicLong idGen = new AtomicLong(0);

    @PostConstruct
    void seed() {
        save(new Product(null, "Laptop", "Developer laptop 16GB RAM",
                new BigDecimal("1299.99"), 25));
        save(new Product(null, "Keyboard", "Mechanical keyboard with RGB",
                new BigDecimal("89.00"), 100));
        save(new Product(null, "Monitor", "27-inch 4K monitor",
                new BigDecimal("349.50"), 40));
    }

    public Product save(Product p) {
        if (p.getId() == null) {
            p.setId(idGen.incrementAndGet());
        }
        products.put(p.getId(), p);
        return p;
    }

    public Collection<Product> findAll() {
        return products.values();
    }

    public Optional<Product> findById(Long id) {
        return Optional.ofNullable(products.get(id));
    }

    public boolean deleteById(Long id) {
        return products.remove(id) != null;
    }
}
