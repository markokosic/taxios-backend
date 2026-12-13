package com.markokosic.minicrm.modules.shift;

import com.markokosic.minicrm.modules.shift.dto.response.ShiftTripResponseDTO;
import com.markokosic.minicrm.modules.shift.model.ShiftTrip;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface ShiftTripMapper {

	@Mapping(source = "flatRateType.id", target = "flatRateTypeId")
	@Mapping(source = "flatRateType.name", target = "flatRateTypeName")
	@Mapping(expression = "java(entity.isFlatRate() ? com.markokosic.minicrm.modules.remuneration.RemunerationModelType.FLAT_RATE : com.markokosic.minicrm.modules.remuneration.RemunerationModelType.PERCENTAGE_SHARE)", target = "remunerationModelType")
	@Mapping(expression = "java(entity.isFlatRate())", target = "isFlatRate")
	ShiftTripResponseDTO toDto(ShiftTrip entity);
}
