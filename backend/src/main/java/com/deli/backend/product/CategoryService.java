package com.deli.backend.product;

import java.util.List;
import java.util.UUID;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import com.deli.backend.common.exceptions.ConflictException;
import com.deli.backend.common.exceptions.NotFoundException;
import com.deli.backend.common.utils.ConstraintViolations;
import com.deli.backend.common.utils.SlugResolver;
import com.deli.backend.product.dtos.CreateCategoryRequest;
import com.deli.backend.product.dtos.UpdateCategoryRequest;
import com.deli.backend.product.entities.Category;
import com.deli.backend.siterebuild.SiteChanges;

import jakarta.transaction.Transactional;

@Service
public class CategoryService {

    private static final Sort DEFAULT_SORT = Sort.by("sortOrder", "name");
    // defined in V2__catalog_schema.sql
    private static final String SLUG_UNIQUE_CONSTRAINT = "uq_categories_slug";

    public final CategoryRepository repo;
    public final ProductRepository productRepo;
    public final SlugResolver slugResolver;
    private final SiteChanges siteChanges;

    public CategoryService(CategoryRepository repo, ProductRepository productRepo, SlugResolver slugResolver,
            SiteChanges siteChanges) {
        this.repo = repo;
        this.productRepo = productRepo;
        this.slugResolver = slugResolver;
        this.siteChanges = siteChanges;
    }

    @Transactional
    public Category create(CreateCategoryRequest data) {
        Category newCategory = CreateCategoryRequest.toEntity(data);
        newCategory.setSlug(slugResolver.resolve(data.slug(), data.name(), s -> repo.findBySlug(s).isPresent()));
        Category saved = saveHandlingSlugConflict(newCategory);
        siteChanges.changed(SiteChanges.CATEGORY);
        return saved;
    }

    public List<Category> findAll() {
        return repo.findAll(DEFAULT_SORT);
    }

    public Category findById(UUID id) {
        return repo.findById(id)
                .orElseThrow(() -> new NotFoundException("Category with id '" + id + "' not found"));
    }

    /**
     * Applies only the fields present in the request. Renaming does not regenerate the slug, so
     * existing URLs stay stable; send {@code slug} explicitly to change it, or send a blank
     * {@code slug} to regenerate it from the (possibly just updated) name.
     */
    @Transactional
    public Category update(UUID id, UpdateCategoryRequest data) {
        Category category = findById(id);

        if (data.name() != null) {
            category.setName(data.name());
        }
        if (data.slug() != null) {
            // exclude this category from the collision check so re-sending its own slug is a no-op
            category.setSlug(slugResolver.resolve(data.slug(), category.getName(),
                    s -> repo.findBySlug(s).filter(other -> !other.getId().equals(id)).isPresent()));
        }
        if (data.sortOrder() != null) {
            category.setSortOrder(data.sortOrder());
        }
        if (data.active() != null) {
            category.setActive(data.active());
        }

        Category saved = saveHandlingSlugConflict(category);
        siteChanges.changed(SiteChanges.CATEGORY);
        return saved;
    }

    /**
     * A category that still has products can't be deleted (409): {@code products.category_id} is
     * NOT NULL with no ON DELETE action, so the delete would otherwise fail at the database as a
     * 500.
     *
     * <p>TODO: interim rule. Whether products may exist without a category is waiting on the
     * client. If they may, this becomes "un-assign the products" (nullable column with
     * {@code ON DELETE SET NULL}) instead of a 409.
     */
    @Transactional
    public void delete(UUID id) {
        Category category = findById(id);
        long productCount = productRepo.countByCategoryId(id);
        if (productCount > 0) {
            throw new ConflictException("Category '" + category.getName() + "' still has " + productCount
                    + (productCount == 1 ? " product" : " products") + ". Move or delete them first");
        }
        repo.delete(category);
        siteChanges.changed(SiteChanges.CATEGORY);
    }

    /**
     * The slug check in {@link SlugResolver} is check-then-act: two concurrent requests can both
     * see a slug as free, and the database's unique constraint rejects the second write. Map that
     * to the same 409 the up-front check gives, instead of letting it surface as a 500.
     *
     * <p>{@code saveAndFlush} (not {@code save}) matters here: it forces the INSERT/UPDATE to run
     * now, inside this try. With {@code save} the SQL would run at commit, after this method has
     * returned, and the violation would escape the catch.
     */
    private Category saveHandlingSlugConflict(Category category) {
        try {
            repo.saveAndFlush(category);
            return category;
        } catch (DataIntegrityViolationException ex) {
            if (ConstraintViolations.isViolationOf(ex, SLUG_UNIQUE_CONSTRAINT)) {
                throw new ConflictException("Slug '" + category.getSlug() + "' already exists");
            }
            throw ex;
        }
    }
}
