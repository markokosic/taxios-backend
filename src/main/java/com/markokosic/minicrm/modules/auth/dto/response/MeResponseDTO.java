package com.markokosic.minicrm.modules.auth.dto.response;

import com.markokosic.minicrm.modules.role.model.Roles;
import com.markokosic.minicrm.modules.role.model.Permission;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Set;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MeResponseDTO {
    @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
    private Long id;
    private String firstName;
    private String lastName;
    @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
    private String email;
    @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
    private Roles role;
    @Schema(description = "Permissions granted to the current user", requiredMode = Schema.RequiredMode.REQUIRED)
    private Set<Permission> permissions;
    @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
    private boolean mustChangePassword;
    @Schema(requiredMode = Schema.RequiredMode.REQUIRED)
    private Long tenantId;
    private String tenantName;
}
