package com.markokosic.minicrm.modules.role.model;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * Roles a user can hold. Which {@link Permission}s a role grants is resolved by
 * {@link com.markokosic.minicrm.modules.role.RolePermissions}, not by the role itself.
 */
@Schema(enumAsRef = true)
public enum Roles {
	OWNER,
	ADMIN,
	DRIVER,
	BACKOFFICE
}
