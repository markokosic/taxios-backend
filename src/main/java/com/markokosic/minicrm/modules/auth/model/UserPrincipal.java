package com.markokosic.minicrm.modules.auth.model;

import com.markokosic.minicrm.modules.role.model.Permission;
import com.markokosic.minicrm.modules.user.User;
import com.markokosic.minicrm.modules.user.model.UserStatus;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.Set;

public class UserPrincipal implements UserDetails {

    private final User user;
    private final Set<Permission> permissions;

    public UserPrincipal(User user, Set<Permission> permissions) {
        this.user = user;
        this.permissions = Set.copyOf(permissions);
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return permissions.stream()
                .map(permission -> new SimpleGrantedAuthority(permission.name()))
                .toList();
    }

    public Set<Permission> getPermissions() {
        return permissions;
    }


    public Long getId(){return user.getId();}
    public String getEmail(){return user.getEmail();}

    @Override
    public String getPassword() {
        return user.getPassword();
    }

    @Override
    public String getUsername() {
        return user.getEmail();
    }

    public Long getTenantId(){return user.getTenantId();}

    @Override
    public boolean isAccountNonExpired() {
//        return UserDetails.super.isAccountNonExpired();
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
//        return UserDetails.super.isAccountNonLocked();
        return true;
    }


    @Override
    public boolean isCredentialsNonExpired() {
//        return UserDetails.super.isCredentialsNonExpired();
        return true;

    }

    @Override
    public boolean isEnabled() {
        return  user.getStatus().equals(UserStatus.ACTIVE);
    }
}
