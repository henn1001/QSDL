package app.api.catalog.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import app.AbstractIntegrationTest;
import app.api.catalog.CategoryService;
import app.api.catalog.contract.Category;
import app.api.catalog.contract.CategoryRequest;
import app.shared.model.CursorPageable;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.transaction.annotation.Transactional;

@Transactional
class CategoryRepositoryTest extends AbstractIntegrationTest {

    @Autowired
    CategoryService categories;

    @Test
    void versionedCrudRemainsVisibleInCursorPages() {
        var older = categories.createCategory(new CategoryRequest("older"));
        var newer = categories.createCategory(new CategoryRequest("newer"));
        var first = categories.getCategorys(new CursorPageable(null, 1, true));
        assertThat(first.items()).extracting(Category::id).containsExactly(newer.id());
        assertThat(first.totalCount()).isEqualTo(2L);

        var updated = categories.updateCategory(older.id(), new CategoryRequest("updated"));
        var second = categories.getCategorys(new CursorPageable(first.nextCursor(), 1, true));
        assertThat(second.items()).containsExactly(updated);
        categories.deleteCategory(updated.id());
        assertThat(categories.getCategorys(new CursorPageable(null, 10, true)).items()).containsExactly(newer);
    }
}
