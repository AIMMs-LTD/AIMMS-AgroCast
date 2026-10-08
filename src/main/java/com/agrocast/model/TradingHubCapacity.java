package com.agrocast.model;

import jakarta.persistence.*;

/** Absorption capacity of a trading post. */
@Entity
@Table(name = "trading_hub_capacity")
public class TradingHubCapacity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "hub_name", unique = true)
    private String hubName;

    @Column(name = "weekly_absorption_limit_tons")
    private double weeklyAbsorptionLimitTons;

    public Long getId() { return id; }

    public String getHubName() { return hubName; }
    public void setHubName(String hubName) { this.hubName = hubName; }

    public double getWeeklyAbsorptionLimitTons() { return weeklyAbsorptionLimitTons; }
    public void setWeeklyAbsorptionLimitTons(double v) { this.weeklyAbsorptionLimitTons = v; }
}
