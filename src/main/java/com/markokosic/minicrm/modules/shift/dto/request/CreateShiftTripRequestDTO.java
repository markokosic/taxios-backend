package com.markokosic.minicrm.modules.shift.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

@Schema(description = "One trip of a shift")
public record CreateShiftTripRequestDTO(
		@Schema(description = "Flat rate type of a flat rate trip; empty for a taximeter trip", example = "1")
		Long flatRateTypeId,

		@Positive
		@Schema(description = "Revenue of the trip. Ignored for a flat rate type with a default price, which is used instead.", example = "12.50")
		BigDecimal revenue
) {}
