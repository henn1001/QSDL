package app.api.catalog.persistence;

import static app.shared.persistence.jooq.Tables.T_CATEGORY;
import static app.shared.persistence.VersionedTable.utcTimestamp;
import static org.jooq.impl.DSL.noCondition;

import app.shared.persistence.jooq.tables.daos.TCategoryDao;
import app.shared.persistence.jooq.tables.records.TCategoryRecord;
import app.shared.model.CursorPage;
import app.shared.model.CursorPageable;
import app.shared.persistence.VersionedTable;
import app.shared.util.TimeUtil;
import java.util.Optional;
import org.jooq.DSLContext;
import org.jooq.conf.RecordDirtyTracking;
import org.jooq.conf.SettingsTools;
import org.jooq.exception.DataChangedException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class CategoryRepository {

    private final VersionedTable<TCategoryRecord> rows;
    private final TCategoryDao dao;
    private final DSLContext recordUpdates;

    public CategoryRepository(DSLContext db) {
        rows = new VersionedTable<>(db, T_CATEGORY, T_CATEGORY.ID, T_CATEGORY.UID, T_CATEGORY.IV,
                T_CATEGORY.CREATION_DATE, T_CATEGORY.MODIFICATION_DATE);
        dao = new TCategoryDao(db.configuration());
        // Scope record settings to this update path; inserts still start at version 0.
        recordUpdates = db.configuration().derive(SettingsTools.clone(db.settings())
                .withExecuteWithOptimisticLocking(true)
                .withRecordDirtyTracking(RecordDirtyTracking.TOUCHED)
                .withReturnAllOnUpdatableRecord(true)).dsl();
    }

    public Optional<TCategoryRecord> findById(long id) {
        return rows.find(T_CATEGORY.ID.eq(id));
    }

    public CursorPage<TCategoryRecord> list(CursorPageable pageable) {
        return rows.page(noCondition(), pageable);
    }

    public TCategoryRecord insert(String name) {
        var values = new TCategoryRecord();
        values.setName(name);
        return rows.insert(values);
    }

    public TCategoryRecord update(TCategoryRecord expected, String name) {
        int previousVersion = expected.getIv();
        // Keep the caller's snapshot unchanged and only write the replacement fields.
        var record = recordUpdates.newRecord(T_CATEGORY);
        record.setId(expected.getId());
        record.setIv(previousVersion);
        record.setName(name);
        record.setModificationDate(utcTimestamp(TimeUtil.now()));
        try {
            record.update(T_CATEGORY.NAME, T_CATEGORY.MODIFICATION_DATE);
        } catch (DataChangedException e) {
            throw new OptimisticLockingFailureException(
                    T_CATEGORY.getName() + " " + expected.getId() + " no longer has version " + previousVersion, e);
        }
        return record;
    }

    @Transactional
    public boolean deleteById(long id) {
        if (rows.lock(T_CATEGORY.ID.eq(id)).isEmpty()) {
            return false;
        }
        dao.deleteById(id);
        return true;
    }
}
