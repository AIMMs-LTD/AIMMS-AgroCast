package com.agrocast.dto;

import com.agrocast.model.AlertStatus;

import java.time.LocalDate;

public record CongestionSummary(
        double peakCongestionIndex,
        LocalDate peakWindowStart,
        int highGlutDays,
        LocalDate firstHighGlutDate,
        double overdueTons,          // mature-but-unharvested tonnage folded into day 0
        int activeParcels,
        AlertStatus overallStatus
) {}
