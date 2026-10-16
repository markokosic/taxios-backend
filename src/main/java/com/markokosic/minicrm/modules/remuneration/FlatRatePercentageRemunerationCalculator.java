package com.markokosic.minicrm.modules.remuneration;

import com.markokosic.minicrm.modules.driver.model.DriverRemunerationConfig;
import com.markokosic.minicrm.modules.driver.model.FlatRatePercentageRemunerationConfig;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Component
public non-sealed class FlatRatePercentageRemunerationCalculator implements IRemunerationCalculator {

	@Override
	public RemunerationModelType getSupportedModelType() {
		return RemunerationModelType.FLAT_RATE_PERCENTAGE;
	}

	@Override
	public RemunerationSplit calculateRemuneration(BigDecimal revenue, DriverRemunerationConfig config) {
		FlatRatePercentageRemunerationConfig fc = (FlatRatePercentageRemunerationConfig) org.hibernate.Hibernate.unproxy(config);
		BigDecimal driverShare = PercentageRemunerationCalculator.applyShare(revenue, fc.getDriverSharePercentage());
		return new RemunerationSplit(revenue.subtract(driverShare), driverShare);
	}
}
