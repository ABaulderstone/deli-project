package com.deli.backend.config.seeder;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import com.deli.backend.product.ProductService;
import com.deli.backend.product.ProductVariantService;
import com.deli.backend.product.dtos.CreateProductRequest;
import com.deli.backend.product.dtos.CreateVariantRequest;
import com.deli.backend.product.dtos.UpdateProductRequest;
import com.deli.backend.product.dtos.UpdateVariantRequest;
import com.deli.backend.product.entities.Category;
import com.deli.backend.product.entities.Product;
import com.deli.backend.product.entities.ProductVariant;

/**
 * Sample products and their variants for local development, created through
 * {@link ProductService} (and {@link ProductVariantService} to deactivate a variant) so every
 * API rule applies. Run by {@link DevCatalogSeeder} after {@link CategorySeeder}.
 *
 * <p>A mix of sizes and units, some variants without prices (prices are optional), and edge cases
 * on purpose: "Truffle Salt" is an inactive product, Brie's "Whole wheel" is an inactive variant,
 * and "Panettone" sits in the inactive "Seasonal" category.
 */
@Component
@Profile("dev")
public class ProductSeeder {

    /** A variant row: size and unit together or both null; prices may be null. */
    private record V(String label, String size, String unit, String price, String wholesale, boolean active) {
        V(String label, String size, String unit, String price, String wholesale) {
            this(label, size, unit, price, wholesale, true);
        }

        CreateVariantRequest toRequest() {
            return new CreateVariantRequest(label, decimal(size), unit, decimal(price), decimal(wholesale));
        }
    }

    private record P(String categorySlug, String name, String description, boolean active, List<V> variants) {
        P(String categorySlug, String name, String description, List<V> variants) {
            this(categorySlug, name, description, true, variants);
        }
    }

    private static final List<P> PRODUCTS = List.of(
            new P("cheese", "Brie de Meaux", "Soft, bloomy-rind cow's milk cheese from Île-de-France.", List.of(
                    new V("200 g", "200", "G", "12.50", "7.80"),
                    new V("Half wheel", "1.5", "KG", "89.00", "58.00"),
                    new V("Whole wheel", "3", "KG", "165.00", "110.00", false))),
            new P("cheese", "Comté 24 Month", "Nutty, crystalline Alpine cheese aged for two years.", List.of(
                    new V("150 g", "150", "G", "12.00", "7.50"),
                    new V("500 g", "500", "G", "36.00", "23.00"))),
            new P("cheese", "Gorgonzola Dolce", "Creamy, mild blue from Lombardy.", List.of(
                    new V("Standard", "200", "G", "10.50", "6.20"))),
            new P("cheese", "Aged Cheddar", null, List.of(
                    new V("250 g", "250", "G", "11.00", "6.50"),
                    new V("1 kg", "1", "KG", "38.00", "24.00"))),
            new P("charcuterie", "Prosciutto di Parma", "Aged 18 months. Sliced to order.", List.of(
                    new V("100 g", "100", "G", "9.50", "5.70"),
                    // priced on request: no prices
                    new V("Whole leg", "7", "KG", null, null))),
            new P("charcuterie", "Finocchiona", "Tuscan salami with fennel seed.", List.of(
                    new V("Standard", "150", "G", "14.00", "8.40"))),
            new P("charcuterie", "Jamón Serrano", null, List.of(
                    new V("Standard", "100", "G", "8.50", "5.00"))),
            new P("olives-antipasti", "Kalamata Olives", "Plump Greek olives in red wine vinegar brine.", List.of(
                    new V("250 g", "250", "G", "6.50", "3.60"),
                    new V("1 kg", "1", "KG", "22.00", "13.00"))),
            new P("olives-antipasti", "Marinated Artichokes", null, List.of(
                    new V("Jar", "280", "ML", "9.00", "5.20"))),
            new P("olives-antipasti", "Sun-dried Tomatoes", "In extra virgin olive oil.", List.of(
                    // retail price only
                    new V("Standard", "200", "G", "7.50", null))),
            new P("bread-bakery", "Sourdough Loaf", "Baked every morning.", List.of(
                    new V("Standard", "1", "EACH", "9.00", "4.50"))),
            new P("bread-bakery", "Baguette", null, List.of(
                    new V("Standard", "1", "EACH", "4.50", "2.10"))),
            new P("bread-bakery", "Rosemary Focaccia", null, List.of(
                    new V("Slice", "1", "SLICE", "4.00", "1.80"),
                    new V("Tray", "1", "EACH", "28.00", "14.00"))),
            new P("pantry", "Extra Virgin Olive Oil", "Cold-pressed, single estate.", List.of(
                    new V("500 ml", "500", "ML", "18.00", "11.00"),
                    new V("1 L", "1", "L", "32.00", "20.00"))),
            new P("pantry", "Aged Balsamic Vinegar", "Barrel-aged for 12 years in Modena.", List.of(
                    new V("250 ml", "250", "ML", "24.00", "15.00"))),
            new P("pantry", "Bronze-cut Spaghetti", null, List.of(
                    // no size, no prices
                    new V("Standard", null, null, null, null),
                    new V("Pack of 4", "4", "PACK", "21.00", "12.00"))),
            new P("pantry", "Truffle Salt", "Back in autumn.", false, List.of(
                    new V("Standard", "100", "G", "19.00", "11.00"))),
            new P("seasonal", "Panettone", "Christmas only.", List.of(
                    new V("Standard", "1", "KG", "39.00", "24.00"))));

    private final ProductService productService;
    private final ProductVariantService variantService;

    public ProductSeeder(ProductService productService, ProductVariantService variantService) {
        this.productService = productService;
        this.variantService = variantService;
    }

    /** Creates every sample product in the categories {@link CategorySeeder} returned. */
    public List<Product> seed(Map<String, Category> categoriesBySlug) {
        List<Product> created = new ArrayList<>();
        for (P seed : PRODUCTS) {
            Category category = categoriesBySlug.get(seed.categorySlug());
            if (category == null) {
                throw new IllegalStateException("No seeded category with slug '" + seed.categorySlug() + "'");
            }
            Product product = productService.create(new CreateProductRequest(category.getId(), seed.name(), null,
                    seed.description(), seed.variants().stream().map(V::toRequest).toList()));

            // the create API makes everything active; switch off the deliberate exceptions after
            for (int i = 0; i < seed.variants().size(); i++) {
                V v = seed.variants().get(i);
                if (!v.active()) {
                    ProductVariant variant = product.getVariants().get(i);
                    variantService.update(product.getId(), variant.getId(), new UpdateVariantRequest(v.label(),
                            decimal(v.size()), v.unit(), decimal(v.price()), decimal(v.wholesale()), false));
                }
            }
            if (!seed.active()) {
                productService.update(product.getId(), new UpdateProductRequest(null, null, null, null, null, false));
            }
            created.add(product);
        }
        return created;
    }

    private static BigDecimal decimal(String value) {
        return value == null ? null : new BigDecimal(value);
    }
}
