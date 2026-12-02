package com.markokosic.minicrm.modules.remuneration;

import com.markokosic.minicrm.modules.driver.model.DriverRemunerationConfig;
import com.markokosic.minicrm.modules.driver.model.FlatRatePercentageRemunerationConfig;
import com.markokosic.minicrm.modules.driver.model.FlatRateRemunerationConfig;
import com.markokosic.minicrm.modules.flatratetype.model.FlatRateType;
import com.markokosic.minicrm.modules.shift.model.ShiftEntryCategory;
import org.hibernate.Hibernate;

import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * Decides which remuneration config applies to a revenue entry.
 * An empty result means that no config claims the revenue, so it goes to the company in full.
 */
public final class RemunerationConfigResolver {

	private RemunerationConfigResolver() {
	}

	public static Optional<DriverRemunerationConfig> resolve(
			List<DriverRemunerationConfig> configs,
			ShiftEntryCategory category,
			FlatRateType flatRateType
	) {
		List<DriverRemunerationConfig> candidates = configs.stream()
				.map(Hibernate::unproxy)
				.map(DriverRemunerationConfig.class::cast)
				.toList();

		return switch (category) {
			case REGULAR -> firstOfType(candidates, RemunerationModelType.PERCENTAGE_SHARE)
					.or(() -> firstOfType(candidates, RemunerationModelType.WEEKLY_FIXED_RATE));
			case WEEKLY -> firstOfType(candidates, RemunerationModelType.WEEKLY_FIXED_RATE);
			case FLAT_RATE -> resolveFlatRate(candidates, flatRateType);
		};
	}

	private static Optional<DriverRemunerationConfig> resolveFlatRate(List<DriverRemunerationConfig> candidates, FlatRateType flatRateType) {
		return findFlatRatePercentage(candidates, flatRateType, true)
				.or(() -> findFlatRatePercentage(candidates, null, false))
				.or(() -> findLegacyFlatRate(candidates, flatRateType, true))
				.or(() -> findLegacyFlatRate(candidates, null, false))
				// without a flat ride addon a rent driver keeps the full revenue, everyone else leaves it to the company
				.or(() -> firstOfType(candidates, RemunerationModelType.WEEKLY_FIXED_RATE));
	}

	private static Optional<DriverRemunerationConfig> findFlatRatePercentage(List<DriverRemunerationConfig> candidates, FlatRateType flatRateType, boolean specific) {
		return candidates.stream()
				.filter(c -> c instanceof FlatRatePercentageRemunerationConfig fc && matchesType(fc.getFlatRateType(), flatRateType, specific))
				.findFirst();
	}

	private static Optional<DriverRemunerationConfig> findLegacyFlatRate(List<DriverRemunerationConfig> candidates, FlatRateType flatRateType, boolean specific) {
		return candidates.stream()
				.filter(c -> c instanceof FlatRateRemunerationConfig fc && matchesType(fc.getFlatRateType(), flatRateType, specific))
				.findFirst();
	}

	private static boolean matchesType(FlatRateType configType, FlatRateType entryType, boolean specific) {
		if (!specific) {
			return configType == null;
		}
		if (configType == null || entryType == null) {
			return false;
		}
		return (entryType.getId() != null && entryType.getId().equals(configType.getId()))
				|| (entryType.getFlatRateCode() != null && entryType.getFlatRateCode().equalsIgnoreCase(configType.getFlatRateCode()));
	}

	private static Optional<DriverRemunerationConfig> firstOfType(List<DriverRemunerationConfig> candidates, RemunerationModelType type) {
		Predicate<DriverRemunerationConfig> isType = c -> c.getType() == type;
		return candidates.stream().filter(isType).findFirst();
	}
}
