package com.agrocast.dto;

import java.time.LocalDate;
import java.util.Map;

public record ParcelResponse(
        Long id,
        String name,
        String owner,
        String cropType,
        String cropLabel,
        double areaHectares,
        LocalDate plantingDate,
        double latitude,
        double longitude,
        Map<String, Object> geometryGeojson,
        LocalDate estimatedHarvestDate,
        String harvestBasis,
        String status,
        double accumulatedGdd,
        double targetGdd,
        double progressPct,
        Integer daysToHarvest,
        double expectedTonnage
) {}