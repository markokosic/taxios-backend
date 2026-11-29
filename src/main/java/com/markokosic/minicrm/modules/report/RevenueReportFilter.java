package com.markokosic.minicrm.modules.report;

import com.markokosic.minicrm.modules.remuneration.RemunerationModelType;
import com.markokosic.minicrm.modules.shift.model.ShiftEntryCategory;

import java.time.LocalDate;

public record RevenueReportFilter(
		LocalDate dateFrom,
		LocalDate dateTo,
		Long driverId,
		Long carId,
		Long flatRateTypeId,
		ShiftEntryCategory entryCategory,
		RemunerationModelType remunerationModel
) {

	public static RevenueReportFilter period(LocalDate dateFrom, LocalDate dateTo) {
		return new RevenueReportFilter(dateFrom, dateTo, null, null, null, null, null);
	}
}
