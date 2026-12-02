package com.markokosic.minicrm.modules.report;

import io.swagger.v3.oas.annotations.media.Schema;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Schema(description = "Single shift or grouped summary row in the revenue report")
public record RevenueReportEntryDTO(
    @Schema(description = "Date of the shift or start of the grouped period, null when grouped by driver or car", example = "2025-05-10")
    LocalDate date,

    @Schema(description = "ID of the shift (populated for single shift rows, null for grouped rows)", example = "50")
    Long shiftId,

    @Schema(description = "Gross revenue amount", example = "200.00")
    BigDecimal revenue,

    @Schema(description = "Company share amount", example = "80.00")
    BigDecimal companyRemuneration,

    @Schema(description = "Driver share amount", example = "120.00")
    BigDecimal driverRemuneration,

    @Schema(description = "Number of shifts represented in this row", example = "1")
    Long entryCount,

    @Schema(description = "List of associated drivers")
    List<DriverInfoDTO> drivers,

    @Schema(description = "Car of the shift or of the group, null when the row spans several cars")
    CarInfoDTO car
) {
}
