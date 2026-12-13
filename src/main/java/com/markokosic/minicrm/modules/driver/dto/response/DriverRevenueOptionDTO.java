package com.markokosic.minicrm.modules.driver.dto.response;

import java.math.BigDecimal;

public record DriverRevenueOptionDTO(
		/** Empty for taximeter trips. */
		Long flatRateTypeId,
		String label,
		BigDecimal defaultPrice,
		BigDecimal driverSharePercentage
) {}
