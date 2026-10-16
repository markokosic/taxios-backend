package com.markokosic.minicrm.modules.driver.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.markokosic.minicrm.common.dto.response.PageResponseDTO;
import com.markokosic.minicrm.exception.ResourceConflictException;
import com.markokosic.minicrm.modules.driver.DriverMapper;
import com.markokosic.minicrm.modules.driver.RemunerationConfigMapper;
import com.markokosic.minicrm.modules.driver.dto.request.*;
import com.markokosic.minicrm.modules.driver.dto.response.AllowedFlatRateTypeDTO;
import com.markokosic.minicrm.modules.driver.dto.response.DriverResponseDTO;
import com.markokosic.minicrm.modules.driver.dto.response.DriverRevenueOptionDTO;
import com.markokosic.minicrm.modules.driver.dto.response.DriverSelectDTO;
import com.markokosic.minicrm.modules.driver.model.Driver;
import com.markokosic.minicrm.modules.driver.model.DriverRemunerationConfig;
import com.markokosic.minicrm.modules.driver.model.DriverStatus;
import com.markokosic.minicrm.modules.driver.model.FlatRateRemunerationConfig;
import com.markokosic.minicrm.modules.driver.model.FlatRatePercentageRemunerationConfig;
import com.markokosic.minicrm.modules.driver.repository.DriverRemunerationConfigRepository;
import com.markokosic.minicrm.modules.driver.repository.DriverRepository;
import com.markokosic.minicrm.modules.remuneration.RemunerationModelRules;
import com.markokosic.minicrm.modules.remuneration.RemunerationModelType;
import com.markokosic.minicrm.modules.flatratetype.model.FlatRateType;
import com.markokosic.minicrm.modules.flatratetype.model.FlatRateTypeStatus;
import com.markokosic.minicrm.modules.flatratetype.repository.FlatRateTypeRepository;
import com.markokosic.minicrm.exception.BadRequestException;
import com.markokosic.minicrm.exception.ResourceNotFoundException;
import com.markokosic.minicrm.modules.shift.model.ShiftEntryCategory;
import com.markokosic.minicrm.modules.user.User;
import com.markokosic.minicrm.modules.user.UserRepository;
import com.markokosic.minicrm.modules.user.UserService;
import com.markokosic.minicrm.modules.user.dto.response.CreateUserResponseDTO;
import com.markokosic.minicrm.modules.user.model.UserStatus;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class DriverService {

	private final DriverMapper driverMapper;
	private final DriverRepository driverRepository;
	private final ObjectMapper objectMapper;
	private final RemunerationConfigMapper remunerationConfigMapper;
	private final DriverLookupService driverLookupService;
	private final DriverRemunerationConfigRepository driverRemunerationConfigRepository;
	private final FlatRateTypeRepository flatRateTypeRepository;
	private final UserRepository userRepository;
	private final UserService userService;

	@Transactional
	public DriverResponseDTO createDriver(CreateDriverRequestDTO request) {
		Driver driver = driverMapper.toEntity(request);

		List<DriverRemunerationConfig> configs = request.remunerationConfigs().stream()
				.map(dto -> mapToRemunerationEntity(dto, driver))
				.toList();

		Set<String> allowedCodes = resolveAllowedFlatRateCodes(request.allowedFlatRateTypeIds());
		validateRemunerationConfigs(configs, allowedCodes);

		driver.initializeWithRemunerationConfigs(configs);
		driver.setAllowedFlatRateCodes(allowedCodes);

		driverRepository.save(driver);

		return toResponse(driver);
	}

	@Transactional(readOnly = true)
	public PageResponseDTO<DriverResponseDTO> getAllDrivers(Pageable pageable) {
		return getDriversByTenant(pageable);
	}

	@Transactional(readOnly = true)
	public DriverResponseDTO getDriverById(Long id) {
		Driver driver = driverLookupService.validateDriverExistsOrThrow(id);
		return toResponse(driver);
	}

	@Transactional(readOnly = true)
	public List<DriverSelectDTO> getAllDriversForSelect() {
		return driverRepository.findAllDriversForSelect();
	}

	@Transactional
	public DriverResponseDTO updateDriver(Long id, UpdateDriverRequestDTO request) {
		Driver driver = driverLookupService.validateDriverExistsOrThrow(id);

		driverMapper.updateEntityFromDto(request, driver);

		if (request.allowedFlatRateTypeIds() != null) {
			driver.setAllowedFlatRateCodes(resolveAllowedFlatRateCodes(request.allowedFlatRateTypeIds()));
		}

		if (request.remunerationConfigs() != null) {
			List<DriverRemunerationConfig> newConfigs = request.remunerationConfigs().stream()
					.map(dto -> mapToRemunerationEntity(dto, driver))
					.toList();

			validateRemunerationConfigs(newConfigs, driver.getAllowedFlatRateCodes());

			driver.syncRemunerationConfigs(newConfigs);
		}

		driverRepository.save(driver);
		return toResponse(driver);

	}

	@Transactional(readOnly = true)
	public DriverResponseDTO getMyDriverProfile(Long userId) {
		Driver driver = driverRepository.findByUserId(userId)
				.orElseThrow(() -> new ResourceNotFoundException("domain.driver.not_found"));
		return toResponse(driver);
	}

	@Transactional(readOnly = true)
	public List<DriverRevenueOptionDTO> getMyRevenueOptions(Long userId) {
		Driver driver = driverRepository.findByUserId(userId)
				.orElseThrow(() -> new ResourceNotFoundException("domain.driver.not_found"));
		return getRevenueOptionsForDriver(driver.getId());
	}

	@Transactional(readOnly = true)
	public List<DriverRevenueOptionDTO> getRevenueOptionsForDriver(Long driverId) {
		Driver driver = driverLookupService.validateDriverExistsOrThrow(driverId);
		List<DriverRemunerationConfig> activeConfigs = driver.getActiveRemunerationConfigs();

		List<DriverRevenueOptionDTO> options = new java.util.ArrayList<>();

		// 1. Regular Trips (Taxameter)
		boolean hasRegular = activeConfigs.stream()
				.anyMatch(c -> RemunerationModelRules.isBase(c.getType()));
		if (hasRegular || activeConfigs.isEmpty()) {
			options.add(new DriverRevenueOptionDTO(
					ShiftEntryCategory.REGULAR, null, "Regular Fare (Taxameter)", null, null
			));
		}

		// 2. Flat rate types, only the ones this driver is explicitly allowed to drive
		List<FlatRateType> activeFlatRates = flatRateTypeRepository.findAllByCurrentIsTrueAndStatus(FlatRateTypeStatus.ACTIVE);
		for (FlatRateType fr : activeFlatRates) {
			if (!driver.isFlatRateTypeAllowed(fr)) {
				continue;
			}
			BigDecimal driverSharePercentage = driver.getRemunerationConfigForEntry(ShiftEntryCategory.FLAT_RATE, fr)
					.filter(FlatRatePercentageRemunerationConfig.class::isInstance)
					.map(c -> ((FlatRatePercentageRemunerationConfig) c).getDriverSharePercentage())
					.orElse(null);
			options.add(new DriverRevenueOptionDTO(
					ShiftEntryCategory.FLAT_RATE, fr.getId(), fr.getName(), fr.getDefaultPrice(), driverSharePercentage
			));
		}

		// 3. Weekly Rent option
		boolean hasWeekly = activeConfigs.stream()
				.anyMatch(c -> c.getType() == RemunerationModelType.WEEKLY_FIXED_RATE);
		if (hasWeekly) {
			options.add(new DriverRevenueOptionDTO(
					ShiftEntryCategory.WEEKLY, null, "Weekly Fixed Fee / Rental", null, null
			));
		}

		return options;
	}

	@Transactional
	public void deleteDriver(Long id) {
		Driver driver = validateDriverDeletion(id);
		driver.setStatus(DriverStatus.DELETED);
		if (driver.getUser() != null) {
			User user = driver.getUser();
			user.setStatus(UserStatus.DELETED);
			userRepository.save(user);
			driver.setUser(null);
		}
	}

	@Transactional
	public void stopRemunerationConfig(Long driverId, Long configId) {
		Driver driver = driverLookupService.validateDriverExistsOrThrow(driverId);
		driver.deactivateConfig(configId);
		driverRepository.save(driver);
	}

	private void validateRemunerationConfigs(List<DriverRemunerationConfig> configs, Set<String> allowedFlatRateCodes) {
		if (configs.stream().anyMatch(c -> !RemunerationModelRules.isCreatable(c.getType()))) {
			throw new BadRequestException("domain.driver.remuneration_model_not_creatable");
		}

		if (configs.stream().noneMatch(c -> RemunerationModelRules.isBase(c.getType()))) {
			throw new BadRequestException("domain.driver.base_model_required");
		}

		Set<RemunerationModelType> types = configs.stream()
				.map(DriverRemunerationConfig::getType)
				.collect(Collectors.toSet());
		if (RemunerationModelRules.findIncompatiblePair(types).isPresent()) {
			throw new BadRequestException("domain.driver.incompatible_remuneration_models");
		}

		boolean hasDuplicates = configs.size() != configs.stream()
				.map(this::validationKey)
				.distinct()
				.count();
		if (hasDuplicates) {
			throw new BadRequestException("domain.driver.multiple_configurations");
		}

		boolean overridesNotAllowedType = configs.stream()
				.filter(FlatRatePercentageRemunerationConfig.class::isInstance)
				.map(c -> ((FlatRatePercentageRemunerationConfig) c).getFlatRateType())
				.anyMatch(t -> t != null && !allowedFlatRateCodes.contains(t.getFlatRateCode()));
		if (overridesNotAllowedType) {
			throw new BadRequestException("domain.driver.flat_rate_type_not_allowed");
		}
	}

	private String validationKey(DriverRemunerationConfig config) {
		if (config instanceof FlatRateRemunerationConfig fc) {
			return config.getType() + "_" + (fc.getFlatRateType() != null ? fc.getFlatRateType().getId() : "ALL");
		}
		if (config instanceof FlatRatePercentageRemunerationConfig fc) {
			return config.getType() + "_" + (fc.getFlatRateType() != null ? fc.getFlatRateType().getId() : "ALL");
		}
		return config.getType().name();
	}

	private Set<String> resolveAllowedFlatRateCodes(List<Long> flatRateTypeIds) {
		Set<String> codes = new HashSet<>();
		if (flatRateTypeIds == null) {
			return codes;
		}
		for (Long id : flatRateTypeIds) {
			FlatRateType type = flatRateTypeRepository.findById(id)
					.orElseThrow(() -> new ResourceNotFoundException("domain.flat_rate_type.not_found"));
			codes.add(type.getFlatRateCode());
		}
		return codes;
	}

	private DriverResponseDTO toResponse(Driver driver) {
		Set<String> allowedCodes = driver.getAllowedFlatRateCodes();
		List<AllowedFlatRateTypeDTO> allowedTypes = allowedCodes.isEmpty() ? List.of() :
				flatRateTypeRepository.findAllByCurrentIsTrue().stream()
						.filter(t -> allowedCodes.contains(t.getFlatRateCode()))
						.map(t -> new AllowedFlatRateTypeDTO(t.getId(), t.getFlatRateCode(), t.getName(), t.getDefaultPrice()))
						.toList();
		return driverMapper.toDto(driver, remunerationConfigMapper).withAllowedFlatRateTypes(allowedTypes);
	}

	private DriverRemunerationConfig mapToRemunerationEntity(CreateRemunerationRequestDTO dto, Driver driver) {
		if (dto instanceof CreateFlatRateRemunerationConfigDTO flatDto && flatDto.flatRateTypeId() != null) {
			FlatRateType flatRateType = flatRateTypeRepository.findById(flatDto.flatRateTypeId())
					.orElseThrow(() -> new ResourceNotFoundException("domain.flat_rate_type.not_found"));
			return remunerationConfigMapper.toFlatRateEntity(flatDto, driver, flatRateType);
		}
		if (dto instanceof CreateFlatRatePercentageRemunerationConfigDTO percentageDto && percentageDto.flatRateTypeId() != null) {
			FlatRateType flatRateType = flatRateTypeRepository.findById(percentageDto.flatRateTypeId())
					.orElseThrow(() -> new ResourceNotFoundException("domain.flat_rate_type.not_found"));
			return remunerationConfigMapper.toFlatRatePercentageEntity(percentageDto, driver, flatRateType);
		}
		return remunerationConfigMapper.toEntity(dto, driver);
	}

	private Driver validateDriverDeletion(Long id) {
		Driver driver = driverLookupService.validateDriverExistsOrThrow(id);

		if (DriverStatus.DELETED.equals(driver.getStatus())) {
			throw new ResourceNotFoundException("domain.driver.not_found");
		}

		return driver;
	}

	private PageResponseDTO<DriverResponseDTO> getDriversByTenant(Pageable pageable) {
		Page<DriverResponseDTO> page = driverRepository.findAllByStatus(DriverStatus.ACTIVE, pageable)
				.map(this::toResponse);
		return PageResponseDTO.from(page);
	}

	@Transactional
	public CreateUserResponseDTO createDriverUser(Long driverId, String emailOverride) {
		Driver driver = driverLookupService.validateDriverExistsOrThrow(driverId);

		if (driver.getUser() != null && driver.getUser().getStatus() == UserStatus.ACTIVE) {
			throw new ResourceConflictException("domain.driver.already_has_user");
		}

		String loginEmail = (emailOverride != null && !emailOverride.isBlank())
				? emailOverride.trim()
				: driver.getEmail();

		return userService.createDriverUser(driver, loginEmail);
	}

	@Transactional
	public void deactivateDriverUser(Long driverId) {
		Driver driver = driverLookupService.validateDriverExistsOrThrow(driverId);

		if (driver.getUser() == null || driver.getUser().getStatus() == UserStatus.DELETED) {
			throw new ResourceNotFoundException("domain.driver.no_active_user");
		}

		User user = driver.getUser();
		user.setStatus(UserStatus.DELETED);
		userRepository.save(user);

		driver.setUser(null);
		driverRepository.save(driver);
	}
}
