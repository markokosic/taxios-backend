package com.markokosic.minicrm.modules.report;

import com.markokosic.minicrm.common.I18nService;
import com.markokosic.minicrm.common.dto.response.ApiResponseDTO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import com.markokosic.minicrm.modules.remuneration.RemunerationModelType;
import com.markokosic.minicrm.modules.role.RequiresPermission;
import com.markokosic.minicrm.modules.shift.model.ShiftEntryCategory;
import com.markokosic.minicrm.modules.role.model.Permission;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

import org.springframework.http.MediaType;

@RestController
@RequestMapping(value = "/reports", produces = MediaType.APPLICATION_JSON_VALUE)
@Slf4j
@RequiredArgsConstructor
@Tag(name = "Reports", description = "Endpoints for generating financial reports and dashboard analytics")
@RequiresPermission(Permission.REPORT_READ)
public class ReportController {

	private final ReportService reportService;
	private final I18nService i18n;

	@GetMapping("/revenue")
	@Operation(summary = "Get revenue report", description = "Generates a revenue report over the approved shifts of a date range. Optional filters narrow the shifts by driver, car, flat rate, revenue category and applied remuneration model; rows can be grouped by period, driver or car.")
	@ApiResponse(responseCode = "200", description = "Revenue report generated successfully")
	@ApiResponse(responseCode = "400", description = "Invalid date range or request parameters", content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
	@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
	public ResponseEntity<ApiResponseDTO<RevenueReportResponseDTO>> getRevenueReport(
			@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateFrom,
			@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate dateTo,
			@RequestParam(required = false) Long driverId,
			@RequestParam(required = false) Long carId,
			@Parameter(description = "Only shifts with revenue from this flat rate, matched across all versions of it")
			@RequestParam(required = false) Long flatRateTypeId,
			@Parameter(description = "Only shifts with revenue of this category")
			@RequestParam(required = false) ShiftEntryCategory entryCategory,
			@Parameter(description = "Only shifts settled with this remuneration model")
			@RequestParam(required = false) RemunerationModelType remunerationModel,
			@RequestParam(required = false) GroupBy groupBy
	) {
		RevenueReportFilter filter = new RevenueReportFilter(dateFrom, dateTo, driverId, carId, flatRateTypeId, entryCategory, remunerationModel);
		RevenueReportResponseDTO revenueReport = reportService.generateRevenueReport(filter, groupBy);
		return ResponseEntity.status(HttpStatus.OK).body(new ApiResponseDTO<>(true, revenueReport, i18n.getMessage("success.fetched")));
	}

	@GetMapping("/dashboard")
	@Operation(summary = "Get dashboard analytics summary", description = "Fetches aggregate analytics (totals, trends) for the dashboard for a given year and optional month.")
	@ApiResponse(responseCode = "200", description = "Dashboard analytics fetched successfully")
	@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
	public ResponseEntity<ApiResponseDTO<DashboardReportDTO>> getDashboardReport(
			@RequestParam int year,
			@RequestParam(required = false) Integer month
	) {
		DashboardReportDTO dashboardReport = reportService.generateDashboardReport(year, month);
		return ResponseEntity.status(HttpStatus.OK).body(new ApiResponseDTO<>(true, dashboardReport, i18n.getMessage("success.fetched")));
	}

	//Alles drüber ist alt und wird gelöscht
//
//	@GetMapping("/query")
//	@Operation(summary = "Query for reporting tool", description = "Fetches analytics for reporting & dashboard with matrics, filters and dimensions")
//	@ApiResponse(responseCode = "200", description = "Query fetched successfully")
//	@ApiResponse(responseCode = "401", description = "Unauthorized", content = @Content(schema = @Schema(implementation = ProblemDetail.class)))
//	public ResponseEntity<ApiResponseDTO<ReportResultDTO>> getQuery(@Valid ReportQueryRequest request) {
//		ReportResult result = reportQueryService.run(request.toQuery());
//		return ResponseEntity.ok(new ApiResponseDTO<>(true, result, i18n.getMessage("success.fetched")));
//	}

}
