package com.markokosic.minicrm.modules.role;

import com.markokosic.minicrm.modules.role.model.Permission;
import com.markokosic.minicrm.modules.role.model.Roles;
import com.markokosic.minicrm.modules.user.User;
import org.springframework.stereotype.Component;

import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

import static com.markokosic.minicrm.modules.role.model.Permission.*;

/**
 * Hard-coded role-to-permission mapping, identical for all tenants.
 */
@Component
public class StaticRolePermissions implements RolePermissions {

	/** Self-service permissions that only make sense for drivers (own shifts, fuel stations). */
	private static final Set<Permission> DRIVER_SELF_SERVICE = Collections.unmodifiableSet(
			EnumSet.of(SHIFT_OWN_READ, SHIFT_OWN_WRITE, FUEL_STATION_READ));

	private static final Map<Roles, Set<Permission>> PERMISSIONS = new EnumMap<>(Map.of(
			Roles.OWNER, management(),
			Roles.ADMIN, management(),
			Roles.DRIVER, EnumSet.of(
					CAR_LOOKUP,
					DRIVER_OWN_READ,
					SHIFT_OWN_READ,
					SHIFT_OWN_WRITE,
					FUEL_STATION_READ
			),
			Roles.BACKOFFICE, EnumSet.noneOf(Permission.class)
	));

	private static Set<Permission> management() {
		Set<Permission> permissions = EnumSet.allOf(Permission.class);
		permissions.removeAll(DRIVER_SELF_SERVICE);
		return permissions;
	}

	@Override
	public Set<Permission> of(User user) {
		return forRole(user.getRoles());
	}

	public Set<Permission> forRole(Roles role) {
		return Collections.unmodifiableSet(PERMISSIONS.getOrDefault(role, EnumSet.noneOf(Permission.class)));
	}
}
