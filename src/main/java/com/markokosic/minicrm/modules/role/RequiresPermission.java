package com.markokosic.minicrm.modules.role;

import com.markokosic.minicrm.modules.role.model.Permission;
import org.springframework.security.access.prepost.PreAuthorize;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Restricts access to callers holding the given {@link Permission}.
 * <p>
 * Type-safe shorthand for {@code @PreAuthorize("hasAuthority('...')")}, resolved through
 * Spring Security's meta-annotation templates
 * ({@link org.springframework.security.core.annotation.AnnotationTemplateExpressionDefaults}).
 * A method-level annotation overrides a class-level one.
 */
@Target({ElementType.METHOD, ElementType.TYPE})
@Retention(RetentionPolicy.RUNTIME)
@Documented
@PreAuthorize("hasAuthority('{value}')")
public @interface RequiresPermission {

	Permission value();
}
