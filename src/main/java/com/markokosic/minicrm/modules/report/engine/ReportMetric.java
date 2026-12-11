package com.markokosic.minicrm.modules.report.engine;

import org.jooq.Field;

import static com.markokosic.minicrm.jooq.Tables.SHIFT_REVENUE_ENTRIES;
import static org.jooq.impl.DSL.coalesce;
import static org.jooq.impl.DSL.sum;

/**
 * What a report counts or sums up. Each value belongs to a {@link ReportDataset}
 * and provides its own aggregate expression.
 * <p>
 * Expressions may only reference the tables of their dataset's base query and never add
 * their own FROM or WHERE parts. The tenant condition lives in the base query only.
 */
public enum ReportMetric {

    REVENUE(ReportDataset.REVENUE_ENTRIES, sum(SHIFT_REVENUE_ENTRIES.REVENUE)),

    /** A REGULAR entry is one trip, a FLAT_RATE entry counts {@code trip_count} trips. */
    TRIP_COUNT(ReportDataset.REVENUE_ENTRIES, sum(coalesce(SHIFT_REVENUE_ENTRIES.TRIP_COUNT, 1L)));

    private final ReportDataset dataset;
    private final Field<? extends Number> expression;

    ReportMetric(ReportDataset dataset, Field<? extends Number> expression) {
        this.dataset = dataset;
        this.expression = expression;
    }

    public ReportDataset dataset() {
        return dataset;
    }

    public Field<? extends Number> expression() {
        return expression;
    }
}
