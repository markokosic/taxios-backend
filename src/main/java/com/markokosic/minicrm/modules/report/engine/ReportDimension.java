package com.markokosic.minicrm.modules.report.engine;

import org.jooq.DatePart;
import org.jooq.Field;

import java.time.LocalDate;
import java.util.function.Function;

import static org.jooq.impl.DSL.trunc;

/**
 * What a report groups by. The grouping expression depends on the {@link ReportDataset},
 * e.g. MONTH uses the dataset's time column.
 * <p>
 * Same rule as {@link ReportMetric}: only expressions on the tables of the base query,
 * no own FROM or WHERE parts.
 */
public enum ReportDimension {

    /** First day of the month. */
    MONTH(ds -> trunc(ds.timeColumn(), DatePart.MONTH).cast(LocalDate.class));

    private final Function<ReportDataset, Field<?>> expression;

    ReportDimension(Function<ReportDataset, Field<?>> expression) {
        this.expression = expression;
    }

    public Field<?> expression(ReportDataset dataset) {
        return expression.apply(dataset);
    }
}
