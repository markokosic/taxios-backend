package com.markokosic.minicrm.modules.shift.dto.request;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

@Schema(description = "A trip of the shift. Existing trips missing from the list are deleted.")
public record UpdateShiftTripRequestDTO(
		@Schema(description = "ID of an existing trip, whose revenue is updated (its flat rate type stays). Empty for a new trip.", example = "100")
		Long id,

		@Schema(description = "Flat rate type of a new flat rate trip; empty for a taximeter trip. Ignored for existing trips.", example = "1")
		Long flatRateTypeId,

		@Positive
		@Schema(description = "Revenue of the trip. Ignored for a flat rate type with a default price, which is used instead.", example = "12.50")
		BigDecimal revenue
) {}
