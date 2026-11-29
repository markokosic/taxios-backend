package com.markokosic.minicrm.modules.driver.model;

import com.markokosic.minicrm.modules.flatratetype.model.FlatRateType;
import com.markokosic.minicrm.modules.remuneration.FlatRatePercentageRemunerationCalculator;
import com.markokosic.minicrm.modules.remuneration.RemunerationModelType;
import com.markokosic.minicrm.modules.remuneration.RemunerationSplit;
import jakarta.persistence.*;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.Objects;

@Entity
@Getter
@Setter
@Table(name = "remuneration_flat_rate_percentage_configs")
@PrimaryKeyJoinColumn(name = "id")
@DiscriminatorValue("FLAT_RATE_PERCENTAGE")
public class FlatRatePercentageRemunerationConfig extends DriverRemunerationConfig {

	/** null applies to all flat rate types the driver is allowed to drive */
	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "flat_rate_type_id")
	private FlatRateType flatRateType;

	@DecimalMin(value = "0.0", message = "{driver.driverRevenueSharePercentage.invalid}")
	@DecimalMax(value = "1.0", message = "{driver.driverRevenueSharePercentage.invalid}")
	@Column(name = "driver_share_percentage", nullable = false, precision = 5, scale = 4)
	private BigDecimal driverSharePercentage;

	@Override
	public RemunerationModelType getType() {
		return RemunerationModelType.FLAT_RATE_PERCENTAGE;
	}

	@Override
	public boolean isIdenticalTo(DriverRemunerationConfig other) {
		if (!(other instanceof FlatRatePercentageRemunerationConfig fOther)) {
			return false;
		}
		Long currentTypeId = flatRateType != null ? flatRateType.getId() : null;
		Long otherTypeId = fOther.getFlatRateType() != null ? fOther.getFlatRateType().getId() : null;
		return areEqual(this.driverSharePercentage, fOther.driverSharePercentage) && Objects.equals(currentTypeId, otherTypeId);
	}

	@Override
	public RemunerationSplit calculateRemuneration(BigDecimal revenue) {
		return new FlatRatePercentageRemunerationCalculator().calculateRemuneration(revenue, this);
	}
}
