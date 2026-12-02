package com.markokosic.minicrm.modules.remuneration;

import java.util.Collection;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static com.markokosic.minicrm.modules.remuneration.RemunerationModelType.*;

/**
 * Single source of truth for which remuneration models exist, which of them can still be created
 * and which combinations are allowed. Adding a model means adding a row here (and the mirror
 * file in the web app) instead of touching validation code.
 */
public final class RemunerationModelRules {

	public enum Category {
		/** Defines how regular revenue is split. A driver needs at least one. */
		BASE,
		/** Optional addition on top of a base model. */
		ADDON,
		/** Kept for historical shifts only, can not be assigned anymore. */
		LEGACY
	}

	private static final Map<RemunerationModelType, Category> CATEGORIES = new EnumMap<>(RemunerationModelType.class);
	private static final Map<RemunerationModelType, Set<RemunerationModelType>> INCOMPATIBLE = new EnumMap<>(RemunerationModelType.class);

	static {
		CATEGORIES.put(PERCENTAGE_SHARE, Category.BASE);
		CATEGORIES.put(WEEKLY_FIXED_RATE, Category.BASE);
		CATEGORIES.put(FIXED_PER_SHIFT, Category.BASE);
		CATEGORIES.put(FLAT_RATE_PERCENTAGE, Category.ADDON);
		CATEGORIES.put(FLAT_RATE, Category.LEGACY);

		// declared once, evaluated symmetrically
		declareIncompatible(WEEKLY_FIXED_RATE, PERCENTAGE_SHARE, FIXED_PER_SHIFT);
	}

	private RemunerationModelRules() {
	}

	private static void declareIncompatible(RemunerationModelType type, RemunerationModelType... others) {
		for (RemunerationModelType other : others) {
			INCOMPATIBLE.computeIfAbsent(type, k -> EnumSet.noneOf(RemunerationModelType.class)).add(other);
			INCOMPATIBLE.computeIfAbsent(other, k -> EnumSet.noneOf(RemunerationModelType.class)).add(type);
		}
	}

	public static Category categoryOf(RemunerationModelType type) {
		return CATEGORIES.get(type);
	}

	public static boolean isCreatable(RemunerationModelType type) {
		return categoryOf(type) != Category.LEGACY;
	}

	public static boolean isIncompatible(RemunerationModelType a, RemunerationModelType b) {
		return INCOMPATIBLE.getOrDefault(a, Set.of()).contains(b);
	}

	public static boolean isBase(RemunerationModelType type) {
		return categoryOf(type) == Category.BASE;
	}

	/** Returns the first incompatible pair found in the given set of types. */
	public static Optional<RemunerationModelType[]> findIncompatiblePair(Collection<RemunerationModelType> types) {
		for (RemunerationModelType a : types) {
			for (RemunerationModelType b : types) {
				if (a.ordinal() < b.ordinal() && isIncompatible(a, b)) {
					return Optional.of(new RemunerationModelType[]{a, b});
				}
			}
		}
		return Optional.empty();
	}
}
