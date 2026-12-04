package com.atrum.agrum.estate;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

@Setter
@Getter
@Entity
@Table(name = "estates")
public class Estate {

    @Id
    @Column(name = "id", nullable = false, unique = true)
    private String id; // e.g., "EST_NW_01" or "ESTATE_A"

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "address", nullable = true)
    private String address;

    @Column(name = "active", nullable = false)
    private Boolean active = true;

    // FSD v2.8 CR-06: a daily total at or above this is Full Day, below it Half Day (3.3)
    @Column(name = "day_full_norm_kg", nullable = false, precision = 10, scale = 2)
    private BigDecimal dayFullNormKg;

    // Overweight for a Full Day = daily total - this
    @Column(name = "ow_full_norm_kg", nullable = false, precision = 10, scale = 2)
    private BigDecimal owFullNormKg;

    // Overweight for a Half Day = daily total - this, not less than 0
    @Column(name = "ow_half_norm_kg", nullable = false, precision = 10, scale = 2)
    private BigDecimal owHalfNormKg;

    @Column(name = "max_daily_transactions", nullable = false)
    private Integer maxDailyTransactions;

    public Estate() {}

    public Estate(String id, String name) {
        this.id = id;
        this.name = name;
    }

}