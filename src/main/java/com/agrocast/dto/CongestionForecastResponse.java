package com.agrocast.dto;

import java.time.LocalDate;
import java.util.List;

public record CongestionForecastResponse(
        LocalDate generatedOn,
        String hubName,
        double baselineCapacityTonsPerWeek,
        int horizonDays,
        double highGlutThreshold,
        CongestionSummary summary,
        List<WeeklyBucket> weeklyBuckets,
        List<DailyForecastPoint> daily
) {}
