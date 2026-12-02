package com.markokosic.minicrm.modules.driver.dto.request;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.markokosic.minicrm.modules.remuneration.RemunerationModelType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;

@Schema(description = "Request payload for the fixed payout per shift, independent of the revenue")
public record CreateFixedPerShiftRemunerationConfigDTO(

		@NotNull
		@Enumerated(EnumType.STRING)
		@Schema(description = "Remuneration model type", example = "FIXED_PER_SHIFT", requiredMode = Schema.RequiredMode.REQUIRED)
		RemunerationModelType remunerationModelType,

		@JsonFormat(shape = JsonFormat.Shape.NUMBER)
		@NotNull
		@PositiveOrZero(message = "{driver.driverFlatRatePayoutPerShift.negative}")
		@Schema(description = "Fixed driver payout per shift in EUR", example = "80.00", requiredMode = Schema.RequiredMode.REQUIRED)
		BigDecimal driverPayoutPerShift

) implements CreateRemunerationRequestDTO {
}
