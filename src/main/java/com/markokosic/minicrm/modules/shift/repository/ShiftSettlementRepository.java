package com.markokosic.minicrm.modules.shift.repository;

import com.markokosic.minicrm.modules.remuneration.RemunerationModelType;
import com.markokosic.minicrm.modules.shift.model.ShiftEntryCategory;
import com.markokosic.minicrm.modules.shift.model.ShiftSettlement;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface ShiftSettlementRepository extends JpaRepository<ShiftSettlement, Long> {

    @Query("""
        SELECT ss FROM ShiftSettlement ss
        JOIN FETCH ss.shift s
        JOIN FETCH s.driver d
        JOIN FETCH s.car c
        WHERE s.shiftStart >= :fromDateTime AND s.shiftStart <= :toDateTime
        AND s.status = 'APPROVED'
        AND (:driverId IS NULL OR d.id = :driverId)
        AND (:carId IS NULL OR c.id = :carId)
        AND (:entryCategory IS NULL OR EXISTS (
            SELECT 1 FROM ShiftRevenueEntry e
            WHERE e.shift = s AND e.entryCategory = :entryCategory AND e.revenue > 0
        ))
        AND (:flatRateTypeId IS NULL OR EXISTS (
            SELECT 1 FROM ShiftRevenueEntry e JOIN e.flatRateType f
            WHERE e.shift = s AND e.revenue > 0
            AND f.flatRateCode = (SELECT selected.flatRateCode FROM FlatRateType selected WHERE selected.id = :flatRateTypeId)
        ))
        AND (:remunerationModel IS NULL OR EXISTS (
            SELECT 1 FROM Shift applied JOIN applied.appliedRemunerationConfigs config
            WHERE applied = s AND config.modelType = :remunerationModel
        ))
        ORDER BY s.shiftStart ASC
    """)
    List<ShiftSettlement> findSettlementsForReport(
            @Param("fromDateTime") LocalDateTime fromDateTime,
            @Param("toDateTime") LocalDateTime toDateTime,
            @Param("driverId") Long driverId,
            @Param("carId") Long carId,
            @Param("flatRateTypeId") Long flatRateTypeId,
            @Param("entryCategory") ShiftEntryCategory entryCategory,
            @Param("remunerationModel") RemunerationModelType remunerationModel
    );
}
