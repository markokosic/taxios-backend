package com.markokosic.minicrm.modules.role;

import com.markokosic.minicrm.modules.role.model.Permission;
import com.markokosic.minicrm.modules.user.User;

import java.util.Set;

/**
 * Single source of truth for which {@link Permission}s a user holds.
 * <p>
 * Used to build the Spring Security authorities of the authenticated user and to expose the
 * permissions to clients via {@code GET /auth/me}. Swap the implementation to move from the
 * hard-coded mapping to configurable (e.g. tenant-specific) role settings.
 */
public interface RolePermissions {

	Set<Permission> of(User user);
}
