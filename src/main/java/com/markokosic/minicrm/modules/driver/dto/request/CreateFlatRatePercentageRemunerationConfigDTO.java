package com.markokosic.minicrm.modules.driver.dto.request;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.markokosic.minicrm.modules.remuneration.RemunerationModelType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

@Schema(description = "Request payload for the percentage share on flat rate ride prices")
public record CreateFlatRatePercentageRemunerationConfigDTO(

		@NotNull
		@Enumerated(EnumType.STRING)
		@Schema(description = "Remuneration model type", example = "FLAT_RATE_PERCENTAGE", requiredMode = Schema.RequiredMode.REQUIRED)
		RemunerationModelType remunerationModelType,

		@JsonFormat(shape = JsonFormat.Shape.NUMBER)
		@NotNull
		@DecimalMin(value = "0.0", inclusive = true, message = "{driver.driverRevenueSharePercentage.invalid}")
		@DecimalMax(value = "1.0", message = "{driver.driverRevenueSharePercentage.invalid}")
		@Schema(description = "Driver share of the flat rate price as factor (e.g. 0.1500 for 15%)", example = "0.1500", requiredMode = Schema.RequiredMode.REQUIRED)
		BigDecimal driverSharePercentage,

		@Schema(description = "Flat rate type this share applies to, empty applies to all allowed flat rate types", nullable = true)
		Long flatRateTypeId

) implements CreateRemunerationRequestDTO {
}
