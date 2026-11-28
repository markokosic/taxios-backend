package com.markokosic.minicrm.modules.driver.dto.response;

import com.markokosic.minicrm.modules.flatratetype.model.FlatRateType;

import java.math.BigDecimal;

public record AllowedFlatRateTypeDTO(
		Long id,
		String flatRateCode,
		String name,
		BigDecimal defaultPrice
) {
	public static AllowedFlatRateTypeDTO from(FlatRateType type) {
		return new AllowedFlatRateTypeDTO(type.getId(), type.getFlatRateCode(), type.getName(), type.getDefaultPrice());
	}
}
