package com.markokosic.minicrm.modules.role;

import com.markokosic.minicrm.modules.role.model.Permission;
import com.markokosic.minicrm.modules.role.model.Roles;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RestController;

import java.lang.reflect.AnnotatedElement;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

class PermissionUsageTest {

	private final StaticRolePermissions rolePermissions = new StaticRolePermissions();

	@Test
	void controllersUseRequiresPermissionInsteadOfRawPreAuthorize() throws Exception {
		assertThat(annotatedElements())
				.allSatisfy(element -> assertThat(element.getAnnotation(PreAuthorize.class)).isNull());
	}

	@Test
	void everyPermissionIsUsedByAnEndpoint() throws Exception {
		List<Permission> used = annotatedElements().stream()
				.map(element -> element.getAnnotation(RequiresPermission.class))
				.filter(Objects::nonNull)
				.map(RequiresPermission::value)
				.toList();

		assertThat(used).containsAll(EnumSet.allOf(Permission.class));
	}

	@Test
	void driverOnlyGetsSelfServicePermissions() {
		assertThat(rolePermissions.forRole(Roles.DRIVER)).containsExactlyInAnyOrder(
				Permission.CAR_LOOKUP,
				Permission.DRIVER_OWN_READ,
				Permission.SHIFT_OWN_READ,
				Permission.SHIFT_OWN_WRITE,
				Permission.FUEL_STATION_READ
		);
	}

	@Test
	void ownerAndAdminGetAllPermissionsExceptDriverSelfService() {
		EnumSet<Permission> expected = EnumSet.allOf(Permission.class);
		expected.removeAll(EnumSet.of(
				Permission.SHIFT_OWN_READ,
				Permission.SHIFT_OWN_WRITE,
				Permission.FUEL_STATION_READ
		));

		assertThat(rolePermissions.forRole(Roles.OWNER)).isEqualTo(expected);
		assertThat(rolePermissions.forRole(Roles.ADMIN)).isEqualTo(expected);
	}

	@Test
	void everyRoleHasAMapping() {
		assertThat(Roles.values()).allSatisfy(role -> assertThat(rolePermissions.forRole(role)).isNotNull());
	}

	private List<AnnotatedElement> annotatedElements() throws ClassNotFoundException {
		ClassPathScanningCandidateComponentProvider scanner = new ClassPathScanningCandidateComponentProvider(false);
		scanner.addIncludeFilter(new AnnotationTypeFilter(RestController.class));

		List<AnnotatedElement> elements = new ArrayList<>();
		for (var candidate : scanner.findCandidateComponents("com.markokosic.minicrm")) {
			Class<?> controller = Class.forName(candidate.getBeanClassName());
			Stream.concat(Stream.of(controller), Arrays.stream(controller.getDeclaredMethods()))
					.map(AnnotatedElement.class::cast)
					.forEach(elements::add);
		}
		return elements;
	}
}
