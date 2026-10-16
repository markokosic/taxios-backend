package com.markokosic.minicrm.modules.remuneration;

import com.markokosic.minicrm.modules.driver.model.DriverRemunerationConfig;
import com.markokosic.minicrm.modules.driver.model.FixedPerShiftRemunerationConfig;
import com.markokosic.minicrm.modules.shift.model.Shift;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Component
public non-sealed class FixedPerShiftRemunerationCalculator implements IRemunerationCalculator {

	@Override
	public RemunerationModelType getSupportedModelType() {
		return RemunerationModelType.FIXED_PER_SHIFT;
	}

	@Override
	public RemunerationSplit calculateRemuneration(BigDecimal revenue, DriverRemunerationConfig config) {
		// the payout is independent from revenue, so the revenue itself stays with the company
		return new RemunerationSplit(revenue, BigDecimal.ZERO);
	}

	@Override
	public RemunerationSplit applyShiftAdjustments(Shift shift, DriverRemunerationConfig config, RemunerationSplit currentSplit) {
		FixedPerShiftRemunerationConfig fc = (FixedPerShiftRemunerationConfig) org.hibernate.Hibernate.unproxy(config);
		BigDecimal payout = fc.getDriverPayoutPerShift() != null ? fc.getDriverPayoutPerShift() : BigDecimal.ZERO;
		return new RemunerationSplit(
				currentSplit.companyRemuneration().subtract(payout).setScale(2, RoundingMode.HALF_UP),
				currentSplit.driverRemuneration().add(payout).setScale(2, RoundingMode.HALF_UP)
		);
	}
}
