package com.markokosic.minicrm.modules.shift;

import com.markokosic.minicrm.modules.shift.model.Shift;
import com.markokosic.minicrm.modules.shift.model.ShiftSettlement;
import com.markokosic.minicrm.modules.shift.repository.ShiftRepository;
import com.markokosic.minicrm.modules.shift.service.ShiftSettlementCalculator;
import com.markokosic.minicrm.modules.tenant.TenantContextHolder;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfSystemProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.support.TransactionTemplate;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Recalculates the settlement of every shift in a database copy and writes stored and recalculated values to a CSV.
 * Nothing is written to the database: each tenant runs in a transaction that is rolled back.
 * <p>
 * Used to prove that a refactoring keeps all settlements unchanged: run it once on the old code (baseline)
 * and once on the new code after the migration, then compare the CSVs. Liquibase runs on startup, so the run
 * on the new code also migrates the copy.
 * <p>
 * Only runs when a database is given, never against the dev database:
 * <pre>
 * ./mvnw test -Dtest=SettlementRecalculationCheck -Dsurefire.failIfNoSpecifiedTests=false \
 *   -Dsettlement.check.url=jdbc:postgresql://localhost:55432/taxi_db \
 *   -Dsettlement.check.username=postgres -Dsettlement.check.password=... \
 *   -Dsettlement.check.label=before
 * </pre>
 * Output: {@code target/settlement-check/<label>.csv}
 */
@SpringBootTest(properties = {
        "logging.level.root=WARN",
        "logging.level.org.hibernate.SQL=WARN",
        "logging.level.org.hibernate.orm.jdbc.bind=WARN",
        "spring.jpa.show-sql=false"
})
@EnabledIfSystemProperty(named = "settlement.check.url", matches = ".+")
class SettlementRecalculationCheck {

    private static final String HEADER = "shift_id;tenant_id;status;stored_total;stored_driver;stored_company;calc_total;calc_driver;calc_company;error";

    @Autowired
    private ShiftRepository shiftRepository;

    @Autowired
    private ShiftSettlementCalculator calculator;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private TransactionTemplate transactionTemplate;

    @DynamicPropertySource
    static void checkDatabase(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> System.getProperty("settlement.check.url"));
        registry.add("spring.datasource.username", () -> System.getProperty("settlement.check.username", "postgres"));
        registry.add("spring.datasource.password", () -> System.getProperty("settlement.check.password", ""));
    }

    @Test
    void recalculateAllSettlements() throws IOException {
        List<Long> tenantIds = jdbcTemplate.queryForList("select distinct tenant_id from shifts order by 1", Long.class);
        List<Row> rows = new ArrayList<>();

        for (Long tenantId : tenantIds) {
            TenantContextHolder.setTenantId(tenantId);
            try {
                transactionTemplate.executeWithoutResult(status -> {
                    for (Shift shift : shiftRepository.findAll()) {
                        rows.add(recalculate(tenantId, shift));
                    }
                    status.setRollbackOnly();
                });
            } finally {
                TenantContextHolder.clear();
            }
        }

        rows.sort(Comparator.comparing(Row::shiftId));
        Path out = Path.of("target", "settlement-check", System.getProperty("settlement.check.label", "run") + ".csv");
        Files.createDirectories(out.getParent());
        List<String> lines = new ArrayList<>();
        lines.add(HEADER);
        rows.forEach(row -> lines.add(row.toCsv()));
        Files.write(out, lines);

        long differing = rows.stream().filter(Row::differs).count();
        System.out.printf("%nSettlement check: %d shifts, %d differ from stored values, %d errors -> %s%n",
                rows.size(), differing, rows.stream().filter(r -> r.error() != null).count(), out.toAbsolutePath());
    }

    private Row recalculate(Long tenantId, Shift shift) {
        ShiftSettlement stored = shift.getSettlement();
        // read before calculating: the calculator updates the same settlement entity
        BigDecimal storedTotal = stored != null ? stored.getTotalRevenue() : null;
        BigDecimal storedDriver = stored != null ? stored.getDriverRemuneration() : null;
        BigDecimal storedCompany = stored != null ? stored.getCompanyRemuneration() : null;
        try {
            ShiftSettlement calculated = calculator.calculate(shift);
            return new Row(shift.getId(), tenantId, String.valueOf(shift.getStatus()),
                    storedTotal, storedDriver, storedCompany,
                    calculated.getTotalRevenue(), calculated.getDriverRemuneration(), calculated.getCompanyRemuneration(), null);
        } catch (RuntimeException e) {
            return new Row(shift.getId(), tenantId, String.valueOf(shift.getStatus()),
                    storedTotal, storedDriver, storedCompany, null, null, null, e.getClass().getSimpleName() + ": " + e.getMessage());
        }
    }

    private record Row(
            Long shiftId, Long tenantId, String status,
            BigDecimal storedTotal, BigDecimal storedDriver, BigDecimal storedCompany,
            BigDecimal calcTotal, BigDecimal calcDriver, BigDecimal calcCompany,
            String error
    ) {
        boolean differs() {
            return error != null
                    || !same(storedTotal, calcTotal)
                    || !same(storedDriver, calcDriver)
                    || !same(storedCompany, calcCompany);
        }

        String toCsv() {
            return String.join(";", String.valueOf(shiftId), String.valueOf(tenantId), status,
                    plain(storedTotal), plain(storedDriver), plain(storedCompany),
                    plain(calcTotal), plain(calcDriver), plain(calcCompany),
                    error != null ? error.replace(';', ',') : "");
        }

        private static boolean same(BigDecimal a, BigDecimal b) {
            return a == null ? b == null : b != null && a.compareTo(b) == 0;
        }

        private static String plain(BigDecimal value) {
            return value != null ? value.setScale(2, java.math.RoundingMode.HALF_UP).toPlainString() : "";
        }
    }
}
