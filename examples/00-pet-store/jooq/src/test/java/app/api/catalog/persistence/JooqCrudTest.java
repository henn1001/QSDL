package app.api.catalog.persistence;

import static app.shared.persistence.jooq.Tables.T_CATEGORY;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.AbstractIntegrationTest;
import app.shared.persistence.jooq.tables.daos.TCategoryDao;
import org.jooq.DSLContext;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

class JooqCrudTest extends AbstractIntegrationTest {

    @Autowired
    DSLContext db;

    @Autowired
    CategoryRepository categories;

    @Autowired
    PlatformTransactionManager transactions;

    @Test
    @Transactional
    void readsByIdWithGeneratedDaoAndRejectsStaleRecordUpdates() {
        var dao = new TCategoryDao(db.configuration());
        var original = categories.insert("original");
        var snapshot = categories.findById(original.getId()).orElseThrow();
        assertThat(dao.findById(original.getId()).getName()).isEqualTo("original");
        assertThat(snapshot.getUid()).isNotBlank();
        assertThat(snapshot.getIv()).isZero();
        assertThat(snapshot.getCreationDate()).isNotNull();
        assertThat(snapshot.getModificationDate()).isNull();

        var updated = categories.update(snapshot, "updated");
        assertThat(updated.getIv()).isEqualTo(1);
        assertThat(updated.getCreationDate()).isEqualTo(snapshot.getCreationDate());
        assertThat(updated.getUid()).isEqualTo(snapshot.getUid());
        assertThat(updated.getModificationDate()).isAfterOrEqualTo(snapshot.getCreationDate());
        assertThatThrownBy(() -> categories.update(snapshot, "stale"))
                .isInstanceOf(OptimisticLockingFailureException.class);
        assertThat(snapshot.getIv()).isZero();
        assertThat(snapshot.getName()).isEqualTo("original");
        assertThat(dao.findById(original.getId()).getName()).isEqualTo("updated");

        // A same-value replacement increments IV, and RETURNING reflects the stored row, not the snapshot.
        db.update(T_CATEGORY).set(T_CATEGORY.UID, "db-side-uid").where(T_CATEGORY.ID.eq(original.getId())).execute();
        var replaced = categories.update(updated, "updated");
        assertThat(replaced.getIv()).isEqualTo(2);
        assertThat(replaced.getUid()).isEqualTo("db-side-uid");

        categories.deleteById(original.getId()); // Delegates to the generated DAO.
        assertThat(dao.findById(original.getId())).isNull();
        assertThatThrownBy(() -> categories.update(replaced, "deleted"))
                .isInstanceOf(OptimisticLockingFailureException.class);
    }

    @Test
    @Transactional
    void nativeRecordInsertStartsAtOneAndTouchedUpdateWritesNull() {
        var inserted = categories.insert("explicit insert");
        var updated = categories.update(inserted, "record update");
        var record = updated.configuration().dsl().newRecord(T_CATEGORY);
        record.setName("native insert");
        record.setCreationDate(inserted.getCreationDate());
        record.insert();
        assertThat(record.getId()).isPositive(); // PostgreSQL identity default
        assertThat(record.getIv()).isEqualTo(1);
        assertThat(record.getUid()).isNull(); // jOOQ does not assign application metadata
        assertThat(record.getModificationDate()).isNull();

        // The sparse record holds null already, but the database has a non-null timestamp.
        var replacement = updated.configuration().dsl().newRecord(T_CATEGORY);
        replacement.setId(updated.getId());
        replacement.setIv(updated.getIv());
        replacement.setModificationDate(null);
        assertThat(replacement.update(T_CATEGORY.MODIFICATION_DATE)).isEqualTo(1);
        assertThat(replacement.getIv()).isEqualTo(2);
        assertThat(categories.findById(updated.getId()).orElseThrow().getModificationDate()).isNull();
    }

    @Test
    @Transactional
    void requiredColumnViolationStillUsesSpringExceptionTranslation() {
        var inserted = categories.insert("required name");
        assertThatThrownBy(() -> categories.update(inserted, null))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void daoDeleteParticipatesInSpringTransaction() {
        var inserted = categories.insert("transactional DAO");
        try {
            new TransactionTemplate(transactions).executeWithoutResult(tx -> {
                categories.deleteById(inserted.getId());
                assertThat(db.fetchExists(T_CATEGORY, T_CATEGORY.ID.eq(inserted.getId()))).isFalse();
                tx.setRollbackOnly();
            });
            assertThat(categories.findById(inserted.getId())).isPresent();
        } finally {
            categories.deleteById(inserted.getId());
        }
    }
}
