package com.markokosic.minicrm.modules.shift.dto.response;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.markokosic.minicrm.modules.car.dto.response.CarSummaryDTO;
import com.markokosic.minicrm.modules.driver.dto.response.DriverSummaryDTO;
import com.markokosic.minicrm.modules.shift.model.ShiftStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import com.markokosic.minicrm.modules.driver.dto.response.AllowedFlatRateTypeDTO;
import com.markokosic.minicrm.modules.driver.dto.response.RemunerationConfigResponseDTO;

public record ShiftResponseDTO(
		Long id,
		DriverSummaryDTO driver,
		CarSummaryDTO car,
		BigDecimal odometerStart,
		BigDecimal odometerEnd,
		BigDecimal kilometersDriven,
		@JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm")
		LocalDateTime shiftStart,
		@JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm")
		LocalDateTime shiftEnd,
		ShiftStatus status,
		BigDecimal weeklyDriverRent,
		ShiftSettlementResponseDTO settlement,
		List<ShiftRevenueEntryResponseDTO> revenues,
		List<RemunerationConfigResponseDTO> appliedRemunerationConfigs,
		List<AllowedFlatRateTypeDTO> allowedFlatRateTypes
) {}
