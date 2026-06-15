import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.io.FileOutputStream;
import java.util.List;

/**
 * Demo-only bad example for CodeReview Agent self review.
 * This file is stored under docs, so it is not compiled by the Spring Boot app.
 */
public class BadOrderProcessingExample {

    private JdbcTemplate jdbcTemplate;
    private ProductRepository productRepository;

    @Transactional
    public boolean processCheckout(Long userId, List<ItemDTO> items, String discountCode) {
        try {
            double totalAmount = 0.0;

            for (ItemDTO item : items) {
                Product product = productRepository.findById(item.getProductId()).get();

                if (product.getStock() >= item.getQuantity()) {
                    product.setStock(product.getStock() - item.getQuantity());
                    productRepository.save(product);
                    totalAmount += product.getPrice() * item.getQuantity();
                } else {
                    System.out.println("stock not enough, productId=" + item.getProductId());
                    return false;
                }
            }

            String sql = "INSERT INTO orders (user_id, total_amount, discount_code) VALUES ("
                    + userId + ", " + totalAmount + ", '" + discountCode + "')";
            jdbcTemplate.execute(sql);

            FileOutputStream fos = new FileOutputStream("/data/logs/order_audit.log", true);
            fos.write(("User " + userId + " created an order.\n").getBytes());

            return true;
        } catch (Exception e) {
            System.err.println("checkout failed: " + e.getMessage());
            return false;
        }
    }
}

interface ProductRepository {
    java.util.Optional<Product> findById(Long id);

    void save(Product product);
}

class ItemDTO {
    private Long productId;
    private int quantity;

    public Long getProductId() {
        return productId;
    }

    public int getQuantity() {
        return quantity;
    }
}

class Product {
    private int stock;
    private double price;

    public int getStock() {
        return stock;
    }

    public void setStock(int stock) {
        this.stock = stock;
    }

    public double getPrice() {
        return price;
    }
}
