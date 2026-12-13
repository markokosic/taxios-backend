package com.markokosic.minicrm.modules.shift.service;

import com.markokosic.minicrm.common.dto.response.PageResponseDTO;
import com.markokosic.minicrm.exception.BadRequestException;
import com.markokosic.minicrm.exception.ForbiddenException;
import com.markokosic.minicrm.exception.ResourceNotFoundException;
import com.markokosic.minicrm.modules.car.CarRepository;
import com.markokosic.minicrm.modules.car.model.Car;
import com.markokosic.minicrm.modules.driver.model.Driver;
import com.markokosic.minicrm.modules.driver.model.DriverRemunerationConfig;
import com.markokosic.minicrm.modules.driver.repository.DriverRepository;
import com.markokosic.minicrm.modules.shift.ShiftMapper;
import com.markokosic.minicrm.modules.shift.dto.request.CreateMyShiftRequestDTO;
import com.markokosic.minicrm.modules.shift.dto.request.CreateShiftRequestDTO;
import com.markokosic.minicrm.modules.shift.dto.request.CreateShiftTripRequestDTO;
import com.markokosic.minicrm.modules.shift.dto.request.UpdateShiftRequestDTO;
import com.markokosic.minicrm.modules.shift.dto.request.UpdateShiftTripRequestDTO;
import com.markokosic.minicrm.modules.shift.dto.response.ShiftResponseDTO;
import com.markokosic.minicrm.modules.flatratetype.model.FlatRateType;
import com.markokosic.minicrm.modules.flatratetype.repository.FlatRateTypeRepository;
import com.markokosic.minicrm.modules.shift.model.Shift;
import com.markokosic.minicrm.modules.shift.model.ShiftSettlement;
import com.markokosic.minicrm.modules.shift.model.ShiftStatus;
import com.markokosic.minicrm.modules.shift.model.ShiftTrip;
import com.markokosic.minicrm.modules.shift.repository.ShiftRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

import com.markokosic.minicrm.modules.shift.util.ShiftValidationUtils;

@Service
@RequiredArgsConstructor
public class ShiftService {

	private final DriverRepository driverRepository;
	private final CarRepository carRepository;
	private final FlatRateTypeRepository flatRateTypeRepository;
	private final ShiftRepository shiftRepository;
	private final ShiftSettlementCalculator shiftSettlementCalculator;
	private final ShiftMapper shiftMapper;

	@Transactional
	public ShiftResponseDTO createShift(CreateShiftRequestDTO request) {
		return createShiftInternal(request, ShiftStatus.APPROVED);
	}

	private ShiftResponseDTO createShiftInternal(CreateShiftRequestDTO request, ShiftStatus status) {
		ShiftValidationUtils.validateShiftParameters(
				request.odometerStart(),
				request.odometerEnd(),
				request.shiftStart(),
				request.shiftEnd()
		);

		Driver driver = driverRepository.findById(request.driverId())
				.orElseThrow(() -> new ResourceNotFoundException("domain.driver.not_found"));

		Car car = carRepository.findById(request.carId())
				.orElseThrow(() -> new ResourceNotFoundException("domain.car.not_found"));

		List<DriverRemunerationConfig> activeConfigs = driver.getActiveRemunerationConfigs();
		if (activeConfigs.isEmpty()) {
			throw new BadRequestException("domain.shift.no_remuneration_config");
		}

		Shift shift = shiftMapper.toShiftEntity(request, driver, car, status);
		shift.setAppliedRemunerationConfigs(new ArrayList<>(activeConfigs));
		shift.setAllowedFlatRateTypes(new ArrayList<>(flatRateTypeRepository.findAllByCurrentIsTrueAndFlatRateCodeIn(driver.getAllowedFlatRateCodes())));

		for (CreateShiftTripRequestDTO tripRequest : request.trips()) {
			shift.addTrip(buildNewTrip(shift, tripRequest.flatRateTypeId(), tripRequest.revenue()));
		}

		shiftSettlementCalculator.calculate(shift, request.weeklyDriverRent());
		Shift saved = shiftRepository.save(shift);
		return shiftMapper.toDto(saved);
	}

	@Transactional
	public ShiftResponseDTO updateShift(Long id, UpdateShiftRequestDTO request) {
		ShiftValidationUtils.validateShiftParameters(
				request.odometerStart(),
				request.odometerEnd(),
				request.shiftStart(),
				request.shiftEnd()
		);

		Shift shift = shiftRepository.findById(id)
				.orElseThrow(() -> new ResourceNotFoundException("domain.shift.not_found"));

		updateShiftMetadata(shift, request);
		syncTrips(shift, request.trips());
		shiftSettlementCalculator.calculate(shift, request.weeklyDriverRent());

		Shift saved = shiftRepository.save(shift);
		return shiftMapper.toDto(saved);
	}

	private void updateShiftMetadata(Shift shift, UpdateShiftRequestDTO request) {
		if (request.carId() != null && (shift.getCar() == null || !request.carId().equals(shift.getCar().getId()))) {
			Car car = carRepository.findById(request.carId())
					.orElseThrow(() -> new ResourceNotFoundException("domain.car.not_found"));
			shift.setCar(car);
		}
		shift.setOdometerStart(request.odometerStart());
		shift.setOdometerEnd(request.odometerEnd());
		shift.setShiftStart(request.shiftStart());
		shift.setShiftEnd(request.shiftEnd());
		if (request.weeklyDriverRent() != null) {
			shift.setWeeklyDriverRent(request.weeklyDriverRent());
		}
	}

	private void syncTrips(Shift shift, List<UpdateShiftTripRequestDTO> tripRequests) {
		deleteRemovedTrips(shift, tripRequests);
		for (UpdateShiftTripRequestDTO tripRequest : tripRequests) {
			if (tripRequest.id() != null) {
				updateExistingTrip(shift, tripRequest);
			} else {
				shift.addTrip(buildNewTrip(shift, tripRequest.flatRateTypeId(), tripRequest.revenue()));
			}
		}
	}

	private void deleteRemovedTrips(Shift shift, List<UpdateShiftTripRequestDTO> tripRequests) {
		Set<Long> requestIds = tripRequests.stream()
				.map(UpdateShiftTripRequestDTO::id)
				.filter(Objects::nonNull)
				.collect(Collectors.toSet());

		shift.getTrips().removeIf(trip -> trip.getId() != null && !requestIds.contains(trip.getId()));
	}

	private void updateExistingTrip(Shift shift, UpdateShiftTripRequestDTO request) {
		ShiftTrip trip = shift.getTrips().stream()
				.filter(t -> request.id().equals(t.getId()))
				.findFirst()
				.orElseThrow(() -> new ResourceNotFoundException("domain.shift_trip.not_found"));

		trip.setRevenue(resolveTripRevenue(request.revenue(), trip.getFlatRateType()));
	}

	private ShiftTrip buildNewTrip(Shift shift, Long flatRateTypeId, BigDecimal requestedRevenue) {
		FlatRateType flatRateType = null;
		if (flatRateTypeId != null) {
			FlatRateType requested = flatRateTypeRepository.findById(flatRateTypeId)
					.orElseThrow(() -> new ResourceNotFoundException("domain.flat_rate_type.not_found"));
			flatRateType = shift.findAllowedFlatRateType(requested)
					.orElseThrow(() -> new BadRequestException("domain.shift.flat_rate_type_not_allowed"));
		}

		ShiftTrip trip = new ShiftTrip();
		trip.setFlatRateType(flatRateType);
		trip.setRevenue(resolveTripRevenue(requestedRevenue, flatRateType));
		return trip;
	}

	/** A flat rate with a default price always uses that price; otherwise the trip needs its own revenue. */
	private BigDecimal resolveTripRevenue(BigDecimal requestedRevenue, FlatRateType flatRateType) {
		BigDecimal revenue = flatRateType != null && flatRateType.getDefaultPrice() != null
				? flatRateType.getDefaultPrice()
				: requestedRevenue;
		if (revenue == null || revenue.signum() <= 0) {
			throw new BadRequestException("domain.shift_trip.revenue_required");
		}
		return revenue;
	}

	@Transactional(readOnly = true)
	public PageResponseDTO<ShiftResponseDTO> getAllShifts(Long driverId, ShiftStatus status, LocalDateTime dateFrom, LocalDateTime dateTo, Pageable pageable) {
		Page<ShiftResponseDTO> page = shiftRepository.findAllFiltered(driverId, dateFrom, dateTo, status, pageable).map(shiftMapper::toDto);
		return PageResponseDTO.from(page);
	}

	@Transactional(readOnly = true)
	public ShiftResponseDTO getShiftById(Long id) {
		Shift shift = shiftRepository.findById(id)
				.orElseThrow(() -> new ResourceNotFoundException("domain.shift.not_found"));
		return shiftMapper.toDto(shift);
	}

	@Transactional
	public void deleteShift(Long id) {
		Shift shift = shiftRepository.findById(id)
				.orElseThrow(() -> new ResourceNotFoundException("domain.shift.not_found"));
		shiftRepository.delete(shift);
	}

	@Transactional(readOnly = true)
	public PageResponseDTO<ShiftResponseDTO> getMyShifts(Long userId, Pageable pageable) {
		Driver driver = driverRepository.findByUserId(userId)
				.orElseThrow(() -> new ResourceNotFoundException("domain.driver.not_found"));
		return getAllShifts(driver.getId(), null, null, null, pageable);
	}

	@Transactional(readOnly = true)
	public ShiftResponseDTO getMyShiftById(Long userId, Long shiftId) {
		Shift shift = findOwnShift(userId, shiftId);

		return shiftMapper.toDto(shift);
	}

	@Transactional
	public ShiftResponseDTO createMyShift(Long userId, CreateMyShiftRequestDTO request) {
		Driver driver = driverRepository.findByUserId(userId)
				.orElseThrow(() -> new ResourceNotFoundException("domain.driver.not_found"));

		CreateShiftRequestDTO internalRequest = new CreateShiftRequestDTO(
				driver.getId(),
				request.carId(),
				request.odometerStart(),
				request.odometerEnd(),
				request.shiftStart(),
				request.shiftEnd(),
				request.weeklyDriverRent(),
				request.trips()
		);

		return createShiftInternal(internalRequest, ShiftStatus.PENDING);
	}

	@Transactional
	public ShiftResponseDTO approveShift(Long id) {
		Shift shift = shiftRepository.findById(id)
				.orElseThrow(() -> new ResourceNotFoundException("domain.shift.not_found"));
		shift.setStatus(ShiftStatus.APPROVED);
		shiftSettlementCalculator.calculate(shift);
		return shiftMapper.toDto(shift);
	}

	@Transactional
	public ShiftResponseDTO rejectShift(Long id) {
		Shift shift = shiftRepository.findById(id)
				.orElseThrow(() -> new ResourceNotFoundException("domain.shift.not_found"));
		shift.setStatus(ShiftStatus.REJECTED);
		return shiftMapper.toDto(shift);
	}

	@Transactional
	public ShiftResponseDTO updateMyShift(Long userId, Long shiftId, UpdateShiftRequestDTO request) {
		ShiftValidationUtils.validateShiftParameters(
				request.odometerStart(),
				request.odometerEnd(),
				request.shiftStart(),
				request.shiftEnd()
		);

		Shift shift = findOwnShift(userId, shiftId);
		requirePending(shift);

		updateShiftMetadata(shift, request);
		syncTrips(shift, request.trips());
		shiftSettlementCalculator.calculate(shift, request.weeklyDriverRent());

		Shift saved = shiftRepository.save(shift);
		return shiftMapper.toDto(saved);
	}

	@Transactional
	public void deleteMyShift(Long userId, Long shiftId) {
		Shift shift = findOwnShift(userId, shiftId);
		requirePending(shift);

		shiftRepository.delete(shift);
	}

	/** The driver's own shift; another driver's shift is reported as not found so its existence is not revealed. */
	private Shift findOwnShift(Long userId, Long shiftId) {
		Driver driver = driverRepository.findByUserId(userId)
				.orElseThrow(() -> new ResourceNotFoundException("domain.driver.not_found"));

		Shift shift = shiftRepository.findById(shiftId)
				.orElseThrow(() -> new ResourceNotFoundException("domain.shift.not_found"));

		if (!shift.getDriver().getId().equals(driver.getId())) {
			throw new ResourceNotFoundException("domain.shift.not_found");
		}

		return shift;
	}

	private void requirePending(Shift shift) {
		if (shift.getStatus() != ShiftStatus.PENDING) {
			throw new ForbiddenException("domain.shift.cannot_modify_approved");
		}
	}
}
