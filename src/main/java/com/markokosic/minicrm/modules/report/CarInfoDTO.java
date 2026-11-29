package com.markokosic.minicrm.modules.report;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "Car information in a report entry")
public record CarInfoDTO(
        @Schema(description = "Unique identifier of the car", example = "3")
        Long id,

        @Schema(description = "License plate of the car", example = "M-TX 1234")
        String licensePlate
) {
}
