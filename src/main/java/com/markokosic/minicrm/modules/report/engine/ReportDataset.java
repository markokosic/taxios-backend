package com.markokosic.minicrm.modules.report.engine;

import org.jooq.Field;

import java.time.LocalDateTime;

import static com.markokosic.minicrm.jooq.Tables.SHIFTS;

/**
 * The data a metric is computed from. Each dataset has its own base query
 * (FROM, joins, tenant condition) in the query builder.
 * <p>
 * The time column is what time dimensions (e.g. {@link ReportDimension#MONTH}) group by.
 */
public enum ReportDataset {

    /** shift_revenue_entries joined with shifts; time = shift start. */
    REVENUE_ENTRIES(SHIFTS.SHIFT_START);

    private final Field<LocalDateTime> timeColumn;

    ReportDataset(Field<LocalDateTime> timeColumn) {
        this.timeColumn = timeColumn;
    }

    public Field<LocalDateTime> timeColumn() {
        return timeColumn;
    }
}
