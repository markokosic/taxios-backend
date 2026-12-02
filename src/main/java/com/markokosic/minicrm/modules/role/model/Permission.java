package com.markokosic.minicrm.modules.role.model;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Fine-grained permissions granted to users via their role.
 * <p>
 * The enum constant name is used verbatim as Spring Security authority, so endpoints are
 * protected with {@code @RequiresPermission(Permission.CAR_READ)}. Which role grants which
 * permission is resolved by {@link com.markokosic.minicrm.modules.role.RolePermissions}.
 * Permissions are also exposed through {@code GET /auth/me} so clients can derive navigation
 * and visibility from the backend instead of hard-coding role checks.
 * <p>
 * {@code *_OWN_*} permissions are scoped to the authenticated user's own data
 * (e.g. {@code /shifts/my}), all others operate on tenant-wide data.
 */
@Schema(enumAsRef = true)
public enum Permission {
	CAR_LOOKUP,
	CAR_READ,
	CAR_WRITE,

	DRIVER_OWN_READ,
	DRIVER_READ,
	DRIVER_WRITE,

	SHIFT_OWN_READ,
	SHIFT_OWN_WRITE,
	SHIFT_READ,
	SHIFT_WRITE,
	SHIFT_APPROVE,

	USER_READ,
	USER_WRITE,

	FLAT_RATE_TYPE_READ,
	FLAT_RATE_TYPE_WRITE,

	REPORT_READ,

	FUEL_STATION_READ
}
