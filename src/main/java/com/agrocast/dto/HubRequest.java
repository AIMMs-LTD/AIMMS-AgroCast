package com.agrocast.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;

public class HubRequest {
    @NotBlank
    private String hubName;

    @Positive
    private double weeklyAbsorptionLimitTons;

    public String getHubName() { return hubName; }
    public void setHubName(String hubName) { this.hubName = hubName; }

    public double getWeeklyAbsorptionLimitTons() { return weeklyAbsorptionLimitTons; }
    public void setWeeklyAbsorptionLimitTons(double v) { this.weeklyAbsorptionLimitTons = v; }
}
