package com.markokosic.minicrm.modules.remuneration;

import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.Set;

import static com.markokosic.minicrm.modules.remuneration.RemunerationModelType.*;
import static org.junit.jupiter.api.Assertions.*;

class RemunerationModelRulesTest {

	@Test
	void everyModelHasACategory() {
		for (RemunerationModelType type : RemunerationModelType.values()) {
			assertNotNull(RemunerationModelRules.categoryOf(type), "missing rule for " + type);
		}
	}

	@Test
	void legacyFlatRateCanNotBeCreatedAnymore() {
		assertFalse(RemunerationModelRules.isCreatable(FLAT_RATE));
		assertTrue(RemunerationModelRules.isCreatable(FLAT_RATE_PERCENTAGE));
		assertTrue(RemunerationModelRules.isCreatable(FIXED_PER_SHIFT));
	}

	@Test
	void weeklyRentIsIncompatibleWithPercentageAndFixedPerShiftInBothDirections() {
		assertTrue(RemunerationModelRules.isIncompatible(WEEKLY_FIXED_RATE, PERCENTAGE_SHARE));
		assertTrue(RemunerationModelRules.isIncompatible(PERCENTAGE_SHARE, WEEKLY_FIXED_RATE));
		assertTrue(RemunerationModelRules.isIncompatible(WEEKLY_FIXED_RATE, FIXED_PER_SHIFT));
		assertTrue(RemunerationModelRules.isIncompatible(FIXED_PER_SHIFT, WEEKLY_FIXED_RATE));
	}

	@Test
	void percentageAndFixedPerShiftCanBeCombined() {
		assertFalse(RemunerationModelRules.isIncompatible(PERCENTAGE_SHARE, FIXED_PER_SHIFT));
		assertTrue(RemunerationModelRules.findIncompatiblePair(Set.of(PERCENTAGE_SHARE, FIXED_PER_SHIFT)).isEmpty());
	}

	@Test
	void flatRatePercentageCanBeCombinedWithEveryBaseModel() {
		for (RemunerationModelType type : EnumSet.of(PERCENTAGE_SHARE, WEEKLY_FIXED_RATE, FIXED_PER_SHIFT)) {
			assertFalse(RemunerationModelRules.isIncompatible(FLAT_RATE_PERCENTAGE, type), "incompatible with " + type);
		}
	}

	@Test
	void findsIncompatiblePairInLargerSet() {
		var pair = RemunerationModelRules.findIncompatiblePair(Set.of(WEEKLY_FIXED_RATE, FLAT_RATE_PERCENTAGE, FIXED_PER_SHIFT));
		assertTrue(pair.isPresent());
	}
}
