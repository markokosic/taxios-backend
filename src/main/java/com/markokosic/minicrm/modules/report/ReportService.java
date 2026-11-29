package com.markokosic.minicrm.modules.report;

import com.markokosic.minicrm.modules.car.model.Car;
import com.markokosic.minicrm.modules.driver.model.Driver;
import com.markokosic.minicrm.modules.shift.model.Shift;
import com.markokosic.minicrm.modules.shift.model.ShiftSettlement;
import com.markokosic.minicrm.modules.shift.repository.ShiftSettlementRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ReportService {

    private final ShiftSettlementRepository shiftSettlementRepository;

    @Transactional(readOnly = true)
    public DashboardReportDTO generateDashboardReport(int year, Integer month) {
        LocalDate from = month != null ? YearMonth.of(year, month).atDay(1) : LocalDate.of(year, 1, 1);
        LocalDate to = month != null ? YearMonth.of(year, month).atEndOfMonth() : LocalDate.of(year, 12, 31);

        List<ShiftSettlement> settlements = findSettlements(RevenueReportFilter.period(from, to));
        Totals totals = Totals.of(settlements);

        return new DashboardReportDTO(year, month, totals.revenue(), totals.company(), totals.driver(), (long) settlements.size());
    }

    @Transactional(readOnly = true)
    public RevenueReportResponseDTO generateRevenueReport(RevenueReportFilter filter, GroupBy groupBy) {
        GroupBy effectiveGroupBy = groupBy != null ? groupBy : GroupBy.NONE;
        List<ShiftSettlement> settlements = findSettlements(filter);

        List<RevenueReportEntryDTO> rows = effectiveGroupBy == GroupBy.NONE
                ? settlements.stream().map(this::toShiftRow).toList()
                : groupRows(settlements, effectiveGroupBy);

        Totals totals = Totals.of(settlements);
        RevenueReportSummaryDTO summary = new RevenueReportSummaryDTO(
                totals.revenue(), totals.company(), totals.driver(), settlements.size());

        return new RevenueReportResponseDTO(filter.dateFrom(), filter.dateTo(), effectiveGroupBy, summary, rows);
    }

    private List<ShiftSettlement> findSettlements(RevenueReportFilter filter) {
        return shiftSettlementRepository.findSettlementsForReport(
                filter.dateFrom().atStartOfDay(),
                filter.dateTo().atTime(LocalTime.MAX),
                filter.driverId(),
                filter.carId(),
                filter.flatRateTypeId(),
                filter.entryCategory(),
                filter.remunerationModel()
        );
    }

    private RevenueReportEntryDTO toShiftRow(ShiftSettlement settlement) {
        Shift shift = settlement.getShift();
        Totals totals = Totals.of(List.of(settlement));
        return new RevenueReportEntryDTO(
                shiftDate(shift),
                shift.getId(),
                totals.revenue(),
                totals.company(),
                totals.driver(),
                1L,
                List.of(toDriverInfo(shift.getDriver())),
                toCarInfo(shift.getCar())
        );
    }

    private List<RevenueReportEntryDTO> groupRows(List<ShiftSettlement> settlements, GroupBy groupBy) {
        Function<ShiftSettlement, Object> key = groupKey(groupBy);
        Map<Object, List<ShiftSettlement>> grouped = settlements.stream()
                .collect(Collectors.groupingBy(key, LinkedHashMap::new, Collectors.toList()));

        return grouped.entrySet().stream()
                .map(group -> {
                    List<ShiftSettlement> members = group.getValue();
                    Totals totals = Totals.of(members);
                    List<DriverInfoDTO> drivers = members.stream()
                            .map(member -> toDriverInfo(member.getShift().getDriver()))
                            .distinct()
                            .toList();
                    LocalDate date = group.getKey() instanceof LocalDate groupDate ? groupDate : null;
                    CarInfoDTO car = groupBy == GroupBy.CAR ? toCarInfo(members.getFirst().getShift().getCar()) : null;
                    return new RevenueReportEntryDTO(
                            date,
                            null,
                            totals.revenue(),
                            totals.company(),
                            totals.driver(),
                            (long) members.size(),
                            drivers,
                            car
                    );
                })
                .toList();
    }

    private Function<ShiftSettlement, Object> groupKey(GroupBy groupBy) {
        return settlement -> {
            Shift shift = settlement.getShift();
            return switch (groupBy) {
                case DAY, NONE -> shiftDate(shift);
                case MONTH -> shiftDate(shift).withDayOfMonth(1);
                case YEAR -> shiftDate(shift).withDayOfYear(1);
                case DRIVER -> shift.getDriver().getId();
                case CAR -> shift.getCar().getId();
            };
        };
    }

    private static LocalDate shiftDate(Shift shift) {
        return shift.getShiftStart().toLocalDate();
    }

    private static DriverInfoDTO toDriverInfo(Driver driver) {
        return new DriverInfoDTO(driver.getId(), driver.getFirstName(), driver.getLastName());
    }

    private static CarInfoDTO toCarInfo(Car car) {
        return new CarInfoDTO(car.getId(), car.getLicensePlate());
    }

    private record Totals(BigDecimal revenue, BigDecimal company, BigDecimal driver) {

        static Totals of(List<ShiftSettlement> settlements) {
            return new Totals(
                    sum(settlements, ShiftSettlement::getTotalRevenue),
                    sum(settlements, ShiftSettlement::getCompanyRemuneration),
                    sum(settlements, ShiftSettlement::getDriverRemuneration)
            );
        }

        private static BigDecimal sum(List<ShiftSettlement> settlements, Function<ShiftSettlement, BigDecimal> amount) {
            return settlements.stream()
                    .map(amount)
                    .filter(Objects::nonNull)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
        }
    }
}
