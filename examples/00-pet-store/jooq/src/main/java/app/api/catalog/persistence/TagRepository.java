package app.api.catalog.persistence;

import static app.shared.persistence.jooq.Tables.T_PET_TO_T_TAG;
import static app.shared.persistence.jooq.Tables.T_TAG;
import static org.jooq.impl.DSL.exists;
import static org.jooq.impl.DSL.noCondition;
import static org.jooq.impl.DSL.selectOne;

import app.shared.persistence.jooq.tables.records.TTagRecord;
import app.shared.model.CursorPage;
import app.shared.model.CursorPageable;
import app.shared.persistence.VersionedTable;
import java.util.Optional;
import org.jooq.DSLContext;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class TagRepository {

    private final DSLContext db;
    private final VersionedTable<TTagRecord> rows;

    public TagRepository(DSLContext db) {
        this.db = db;
        rows = new VersionedTable<>(db, T_TAG, T_TAG.ID, T_TAG.UID, T_TAG.IV,
                T_TAG.CREATION_DATE, T_TAG.MODIFICATION_DATE);
    }

    public Optional<TTagRecord> findById(long id) {
        return rows.find(T_TAG.ID.eq(id));
    }

    public CursorPage<TTagRecord> list(CursorPageable pageable) {
        return rows.page(noCondition(), pageable);
    }

    public CursorPage<TTagRecord> listForPet(long petId, CursorPageable pageable) {
        return rows.page(exists(selectOne().from(T_PET_TO_T_TAG)
                .where(T_PET_TO_T_TAG.PET_ID.eq(petId).and(T_PET_TO_T_TAG.TAG_ID.eq(T_TAG.ID)))), pageable);
    }

    public boolean attach(long petId, long tagId) {
        return db.insertInto(T_PET_TO_T_TAG, T_PET_TO_T_TAG.PET_ID, T_PET_TO_T_TAG.TAG_ID)
                .values(petId, tagId).onConflict(T_PET_TO_T_TAG.PET_ID, T_PET_TO_T_TAG.TAG_ID)
                .doNothing().execute() == 1;
    }

    public boolean detach(long petId, long tagId) {
        return db.deleteFrom(T_PET_TO_T_TAG)
                .where(T_PET_TO_T_TAG.PET_ID.eq(petId).and(T_PET_TO_T_TAG.TAG_ID.eq(tagId)))
                .execute() == 1;
    }

    public TTagRecord insert(String name) {
        var values = new TTagRecord();
        values.setName(name);
        return rows.insert(values);
    }

    public TTagRecord update(TTagRecord expected, String name) {
        var values = new TTagRecord();
        values.setName(name);
        return rows.update(noCondition(), expected, values);
    }

    @Transactional
    public boolean deleteById(long id) {
        var scope = T_TAG.ID.eq(id);
        if (rows.lock(scope).isEmpty()) {
            return false;
        }
        db.deleteFrom(T_PET_TO_T_TAG).where(T_PET_TO_T_TAG.TAG_ID.eq(id)).execute();
        rows.delete(scope);
        return true;
    }
}
