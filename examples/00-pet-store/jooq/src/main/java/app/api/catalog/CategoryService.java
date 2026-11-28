package app.api.catalog;

import app.api.catalog.contract.Category;
import app.api.catalog.contract.CategoryRequest;
import app.api.catalog.mapping.CategoryMapper;
import app.api.catalog.persistence.CategoryRepository;
import app.shared.persistence.jooq.tables.records.TCategoryRecord;
import app.shared.exception.AppExceptionUtil;
import app.shared.model.CursorPage;
import app.shared.model.CursorPageable;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CategoryService {

    private final CategoryRepository repository;
    private final CategoryMapper mapper;

    private TCategoryRecord requireCategory(long id) {
        return repository.findById(id).orElseThrow(() -> AppExceptionUtil.entityNotFound(Category.class, id));
    }

    @Transactional(readOnly = true)
    public CursorPage<Category> getCategorys(CursorPageable pageable) {
        return repository.list(pageable).map(mapper::toResponse);
    }

    @Transactional
    public Category createCategory(CategoryRequest request) {
        return mapper.toResponse(repository.insert(request.name()));
    }

    @Transactional(readOnly = true)
    public Category getCategory(Long id) {
        return mapper.toResponse(requireCategory(id));
    }

    @Transactional
    public Category updateCategory(Long id, CategoryRequest request) {
        return mapper.toResponse(repository.update(requireCategory(id), request.name()));
    }

    @Transactional
    public Void deleteCategory(Long id) {
        if (!repository.deleteById(id)) {
            throw AppExceptionUtil.entityNotFound(Category.class, id);
        }
        return null;
    }
}
