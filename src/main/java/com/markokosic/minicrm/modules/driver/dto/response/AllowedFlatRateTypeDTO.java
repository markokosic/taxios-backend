package com.markokosic.minicrm.modules.driver.dto.response;

import java.math.BigDecimal;

public record AllowedFlatRateTypeDTO(
		Long id,
		String flatRateCode,
		String name,
		BigDecimal defaultPrice
) {}
