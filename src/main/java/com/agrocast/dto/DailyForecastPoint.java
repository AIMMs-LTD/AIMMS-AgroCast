package com.agrocast.dto;

import com.agrocast.model.AlertStatus;

import java.time.LocalDate;

public record DailyForecastPoint(
        LocalDate date,
        double harvestTonsToday,     // tonnage of parcels maturing on this exact day
        LocalDate windowStart,
        LocalDate windowEnd,
        double rolling7dTons,        // projected volume maturing in [date, date+6]
        int parcelsInWindow,
        double baselineCapacityTons,
        double congestionIndex,
        AlertStatus alertStatus
) {}
