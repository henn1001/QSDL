package app.shared.persistence;

import app.shared.model.CursorPage;
import app.shared.model.CursorPageable;
import app.shared.util.IdGenerator;
import app.shared.util.TimeUtil;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.Optional;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.Table;
import org.jooq.UpdatableRecord;
import org.springframework.dao.OptimisticLockingFailureException;

/** Common metadata and cursor rules for the example's versioned tables. */
public record VersionedTable<R extends UpdatableRecord<R>>(
        DSLContext db, Table<R> table, Field<Long> id, Field<String> uid, Field<Integer> version,
        Field<LocalDateTime> created, Field<LocalDateTime> modified) {

    public Optional<R> find(Condition scope) {
        return db.selectFrom(table).where(scope).fetchOptional();
    }

    public Optional<R> lock(Condition scope) {
        return db.selectFrom(table).where(scope).forUpdate().fetchOptional();
    }

    public R insert(R values) {
        values.set(uid, IdGenerator.createId());
        values.set(version, 0);
        values.set(created, utcTimestamp(TimeUtil.now()));
        return db.insertInto(table).set(values).returning().fetchSingle();
    }

    public R update(Condition scope, R expected, R values) {
        int previousVersion = expected.get(version);
        values.set(version, previousVersion + 1);
        values.set(modified, utcTimestamp(TimeUtil.now()));
        return db.update(table).set(values)
                .where(scope.and(id.eq(expected.get(id))).and(version.eq(previousVersion)))
                .returning()
                .fetchOptional()
                .orElseThrow(() -> new OptimisticLockingFailureException(
                        table.getName() + " " + expected.get(id) + " no longer has version " + previousVersion));
    }

    public void delete(Condition scope) {
        db.deleteFrom(table).where(scope).execute();
    }

    public CursorPage<R> page(Condition scope, CursorPageable pageable) {
        var rows = db.selectFrom(table).where(scope.and(id.le(pageable.cursor())))
                .orderBy(id.desc()).limit(pageable.limit() + 1).fetch();
        Long count = pageable.count() ? (long) db.fetchCount(table, scope) : null;
        String next = null;
        if (rows.size() > pageable.limit()) {
            var omitted = rows.removeLast().get(id);
            next = Base64.getEncoder().encodeToString(omitted.toString().getBytes(StandardCharsets.UTF_8));
        }
        return new CursorPage<>(rows, next, count);
    }

    // The existing PostgreSQL TIMESTAMP columns store UTC, without an offset.
    public static LocalDateTime utcTimestamp(OffsetDateTime value) {
        return value.withOffsetSameInstant(ZoneOffset.UTC).toLocalDateTime();
    }

    public static OffsetDateTime utcOffset(LocalDateTime value) {
        return value == null ? null : value.atOffset(ZoneOffset.UTC);
    }
}
