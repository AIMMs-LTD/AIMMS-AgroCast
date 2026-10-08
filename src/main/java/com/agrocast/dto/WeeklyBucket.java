package com.agrocast.dto;

import com.agrocast.model.AlertStatus;

import java.time.LocalDate;

public record WeeklyBucket(
        String label,
        LocalDate startDate,
        LocalDate endDate,
        double projectedTons,
        double baselineCapacityTons,
        double congestionIndex,
        int parcelCount,
        AlertStatus alertStatus
) {}
