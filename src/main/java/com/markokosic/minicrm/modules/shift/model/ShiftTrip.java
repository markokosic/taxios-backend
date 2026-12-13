package com.markokosic.minicrm.modules.shift.model;

import com.markokosic.minicrm.modules.flatratetype.model.FlatRateType;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.TenantId;

import java.math.BigDecimal;

/** One trip of a shift. A trip with a flat rate type is a flat rate trip, otherwise a taximeter trip. */
@Entity
@Getter
@Setter
@NoArgsConstructor
@Table(name = "shift_trips")
public class ShiftTrip {

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@TenantId
	@Column(name = "tenant_id", nullable = false, updatable = false)
	private Long tenantId;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "shift_id", nullable = false)
	private Shift shift;

	@ManyToOne(fetch = FetchType.LAZY)
	@JoinColumn(name = "flat_rate_type_id")
	private FlatRateType flatRateType;

	/** For a flat rate trip, the price valid when the trip was recorded. */
	@Column(name = "revenue", nullable = false, precision = 19, scale = 2)
	private BigDecimal revenue;

	public boolean isFlatRate() {
		return flatRateType != null;
	}
}
