package com.agrocast.dto;

import java.time.LocalDate;

/** Internal result of the GDD engine's projection -- not an HTTP response shape by itself. */
public record GrowthProjection(
        LocalDate plantingDate,
        double targetGdd,
        double accumulatedGdd,      // accumulated up to and including "today"
        double progressPct,         // 0-100 (capped)
        LocalDate harvestDate,      // null if not reached within maxGrowthDays
        Integer daysToHarvest,      // negative/0 if already mature; null if harvestDate is null
        String basis,               // observed_forecast | climatology | unknown
        boolean usedSyntheticWeather
) {}
