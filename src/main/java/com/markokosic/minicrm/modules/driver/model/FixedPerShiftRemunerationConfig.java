package com.markokosic.minicrm.modules.driver.model;

import com.markokosic.minicrm.modules.remuneration.FixedPerShiftRemunerationCalculator;
import com.markokosic.minicrm.modules.remuneration.RemunerationModelType;
import com.markokosic.minicrm.modules.remuneration.RemunerationSplit;
import jakarta.persistence.*;
import jakarta.validation.constraints.DecimalMin;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Entity
@Getter
@Setter
@Table(name = "remuneration_fixed_per_shift_configs")
@PrimaryKeyJoinColumn(name = "id")
@DiscriminatorValue("FIXED_PER_SHIFT")
public class FixedPerShiftRemunerationConfig extends DriverRemunerationConfig {

	@DecimalMin(value = "0.0", message = "{driver.driverFlatRatePayoutPerShift.negative}")
	@Column(name = "driver_payout_per_shift", nullable = false, precision = 19, scale = 2)
	private BigDecimal driverPayoutPerShift;

	@Override
	public RemunerationModelType getType() {
		return RemunerationModelType.FIXED_PER_SHIFT;
	}

	@Override
	public boolean isIdenticalTo(DriverRemunerationConfig other) {
		return other instanceof FixedPerShiftRemunerationConfig fOther
				&& areEqual(this.driverPayoutPerShift, fOther.driverPayoutPerShift);
	}

	@Override
	public RemunerationSplit calculateRemuneration(BigDecimal revenue) {
		return new FixedPerShiftRemunerationCalculator().calculateRemuneration(revenue, this);
	}
}
