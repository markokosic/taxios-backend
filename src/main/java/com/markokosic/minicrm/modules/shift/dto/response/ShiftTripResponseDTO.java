package com.markokosic.minicrm.modules.shift.dto.response;

import com.markokosic.minicrm.modules.remuneration.RemunerationModelType;

import java.math.BigDecimal;

public record ShiftTripResponseDTO(
		Long id,
		Long flatRateTypeId,
		String flatRateTypeName,
		RemunerationModelType remunerationModelType,
		boolean isFlatRate,
		BigDecimal revenue
) {}
