package com.deli.backend.config.seeder;

import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import com.deli.backend.product.CategoryRepository;
import com.deli.backend.product.ProductRepository;
import com.deli.backend.product.entities.Category;
import com.deli.backend.product.entities.Product;

/**
 * Fills an empty dev catalog with sample data on startup: {@link CategorySeeder}, then
 * {@link ProductSeeder}, then {@link ProductImageSeeder}. It only runs when there are <b>no categories and no products</b>, so a
 * wiped database refills itself ({@code make wipe-dev}, then {@code make run}) while anything deleted in the CRM doesn't keep coming back. One transaction:
 * if any item fails validation, nothing is seeded. Turn it off with {@code app.seed.catalog=false}.
 */
@Component
@Profile("dev")
@Order(2) // after DevUserSeeder
@ConditionalOnProperty(name = "app.seed.catalog", havingValue = "true", matchIfMissing = true)
public class DevCatalogSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DevCatalogSeeder.class);

    private final CategoryRepository categoryRepo;
    private final ProductRepository productRepo;
    private final CategorySeeder categorySeeder;
    private final ProductSeeder productSeeder;
    private final ProductImageSeeder imageSeeder;
    private final TransactionTemplate transactionTemplate;

    public DevCatalogSeeder(CategoryRepository categoryRepo, ProductRepository productRepo,
            CategorySeeder categorySeeder, ProductSeeder productSeeder, ProductImageSeeder imageSeeder,
            TransactionTemplate transactionTemplate) {
        this.categoryRepo = categoryRepo;
        this.productRepo = productRepo;
        this.categorySeeder = categorySeeder;
        this.productSeeder = productSeeder;
        this.imageSeeder = imageSeeder;
        this.transactionTemplate = transactionTemplate;
    }

    @Override
    public void run(String... args) {
        if (categoryRepo.count() > 0 || productRepo.count() > 0) {
            log.info("Catalog already has data: skipping the sample catalog");
            return;
        }
        transactionTemplate.executeWithoutResult(status -> {
            Map<String, Category> categories = categorySeeder.seed();
            List<Product> products = productSeeder.seed(categories);
            int images = imageSeeder.seed(products);
            log.info("Seeded sample catalog: {} categories, {} products, {} images", categories.size(),
                    products.size(), images);
        });
    }
}
