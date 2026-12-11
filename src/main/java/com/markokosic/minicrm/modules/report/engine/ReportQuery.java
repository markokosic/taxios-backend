package com.markokosic.minicrm.modules.report.engine;

import java.util.List;

/**
 * Describes a report: metrics x dimensions x filter.
 * <p>
 * Lists keep the requested order, which is also the column order in the result.
 */
public record ReportQuery(
        List<ReportMetric> metrics,
        List<ReportDimension> dimensions,
        ReportFilter filter
) {

    public ReportQuery {
        metrics = List.copyOf(metrics);
        dimensions = List.copyOf(dimensions);
    }
}
