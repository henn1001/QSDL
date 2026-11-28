package app.api.catalog.persistence;

import static app.shared.persistence.jooq.Tables.T_PET;
import static app.shared.persistence.jooq.Tables.T_PET_TO_T_TAG;
import static org.jooq.impl.DSL.noCondition;

import app.api.catalog.contract.GetPetsFilter;
import app.api.catalog.contract.PetRequest;
import app.api.catalog.mapping.PetMapper;
import app.shared.persistence.jooq.tables.records.TPetRecord;
import app.shared.model.CursorPage;
import app.shared.model.CursorPageable;
import app.shared.persistence.VersionedTable;
import java.util.Optional;
import org.jooq.DSLContext;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class PetRepository {

    private final DSLContext db;
    private final VersionedTable<TPetRecord> rows;
    private final CategoryRepository categories;
    private final PetMapper mapper;

    public PetRepository(DSLContext db, CategoryRepository categories, PetMapper mapper) {
        this.db = db;
        this.categories = categories;
        this.mapper = mapper;
        rows = new VersionedTable<>(db, T_PET, T_PET.ID, T_PET.UID, T_PET.IV,
                T_PET.CREATION_DATE, T_PET.MODIFICATION_DATE);
    }

    public Optional<TPetRecord> findById(long id) {
        return rows.find(T_PET.ID.eq(id));
    }

    public CursorPage<TPetRecord> list(GetPetsFilter filter, CursorPageable pageable) {
        var condition = noCondition();
        if (filter != null && filter.name() != null) {
            condition = condition.and(T_PET.NAME.eq(filter.name()));
        }
        if (filter != null && filter.status() != null && !filter.status().isEmpty()) {
            condition = condition.and(T_PET.STATUS.in(filter.status().stream().map(mapper::statusName).toList()));
        }
        return rows.page(condition, pageable);
    }

    @Transactional
    public TPetRecord insert(PetRequest request) {
        Long categoryId = request.category() == null ? null : categories.insert(request.category().name()).getId();
        return rows.insert(mapper.toRecord(request, categoryId));
    }

    @Transactional
    public TPetRecord update(TPetRecord expected, PetRequest request) {
        Long previousCategory = expected.getCategoryCategoryId();
        Long categoryId = null;
        if (request.category() != null) {
            categoryId = previousCategory != null ? previousCategory : categories.insert(request.category().name()).getId();
        }

        var updated = rows.update(noCondition(), expected, mapper.toRecord(request, categoryId));
        if (previousCategory != null) {
            if (categoryId == null) {
                categories.deleteById(previousCategory);
            } else {
                var category = categories.findById(previousCategory).orElseThrow();
                if (!category.getName().equals(request.category().name())) {
                    categories.update(category, request.category().name());
                }
            }
        }
        return updated;
    }

    @Transactional
    public boolean deleteById(long id) {
        var scope = T_PET.ID.eq(id);
        var pet = rows.lock(scope);
        if (pet.isEmpty()) {
            return false;
        }
        db.deleteFrom(T_PET_TO_T_TAG).where(T_PET_TO_T_TAG.PET_ID.eq(id)).execute();
        rows.delete(scope);
        Long categoryId = pet.orElseThrow().getCategoryCategoryId();
        if (categoryId != null) {
            categories.deleteById(categoryId);
        }
        return true;
    }

}
