package com.markokosic.minicrm.modules.report.engine;

import java.time.LocalDate;

/**
 * Which data a report covers. The date range is required and refers to the shift start.
 */
public record ReportFilter(
        LocalDate dateFrom,
        LocalDate dateTo
) {
}
