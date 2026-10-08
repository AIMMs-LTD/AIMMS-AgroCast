package com.agrocast.service;

import com.agrocast.config.AppProperties;
import com.agrocast.config.CropProfile;
import com.agrocast.dto.GrowthProjection;
import com.agrocast.model.Parcel;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * Growing Degree Day (GDD) engine.
 *
 * Plants mature by accumulated *thermal time*, not calendar days:
 *     GDD_day = max( (Tmax + Tmin) / 2 - Tbase , 0 )
 *
 * The engine walks day-by-day from the planting date, adding GDD from:
 *   1. real observed history (Open-Meteo archive, via WeatherService)
 *   2. the ~14-day forecast  (Open-Meteo forecast)
 *   3. a climatological extrapolation (mean GDD/day of the trailing 30 days) beyond that
 * ...and reports the first date the running total reaches the crop's target (1200 for cabbage).
 *
 * {@link #projectFromSeries} is pure (no I/O) and unit-testable on its own;
 * {@link #estimateGrowth} is the thin wrapper that pulls real weather in.
 */
@Service
public class GddEngine {

    private final AppProperties props;

    public GddEngine(AppProperties props) {
        this.props = props;
    }

    public static double computeDailyGdd(double tMax, double tMin, double tBase) {
        return Math.max((tMax + tMin) / 2.0 - tBase, 0.0);
    }

    public GrowthProjection projectFromSeries(
            LocalDate plantingDate,
            Map<LocalDate, Double> dailyGdd,
            LocalDate today,
            double targetGdd,
            double climatologyGdd,
            LocalDate lastDataDate,
            int maxDays
    ) {
        double cumulative = 0.0;
        double accumulatedToday = 0.0;
        LocalDate harvest = null;
        String basis = "unknown";
        LocalDate day = plantingDate;

        for (int i = 0; i < maxDays; i++) {
            cumulative += dailyGdd.getOrDefault(day, climatologyGdd);
            if (!day.isAfter(today)) {
                accumulatedToday = cumulative;
            }
            if (harvest == null && cumulative >= targetGdd) {
                harvest = day;
                basis = (lastDataDate != null && !day.isAfter(lastDataDate)) ? "observed_forecast" : "climatology";
            }
            if (harvest != null && !day.isBefore(today)) {
                break;
            }
            day = day.plusDays(1);
        }

        Integer daysToHarvest = harvest == null ? null : (int) (harvest.toEpochDay() - today.toEpochDay());
        double progressPct = Math.min(100.0, accumulatedToday / targetGdd * 100.0);

        return new GrowthProjection(
                plantingDate, targetGdd,
                Math.round(accumulatedToday * 10.0) / 10.0,
                Math.round(progressPct * 10.0) / 10.0,
                harvest, daysToHarvest, basis, false);
    }

    /** Fetch weather for a parcel's location and project its harvest date. */
    public GrowthProjection estimateGrowth(
            WeatherService weather, LocalDate plantingDate, double latitude, double longitude,
            String cropType, LocalDate today
    ) {
        CropProfile crop = CropProfile.get(cropType);

        LocalDate fetchStart = plantingDate.isBefore(today.minusDays(props.getClimatologyWindowDays()))
                ? plantingDate : today.minusDays(props.getClimatologyWindowDays());
        LocalDate fetchEnd = today.plusDays(props.getForecastHorizonDays());

        WeatherService.WeatherResult result = weather.getDailyTemperatures(latitude, longitude, fetchStart, fetchEnd, today);

        Map<LocalDate, Double> dailyGdd = new java.util.HashMap<>();
        for (WeatherService.DailyTemp t : result.temps()) {
            dailyGdd.put(t.date(), computeDailyGdd(t.tMax(), t.tMin(), crop.tBaseC()));
        }

        LocalDate windowStart = today.minusDays(props.getClimatologyWindowDays());
        List<Double> recent = dailyGdd.entrySet().stream()
                .filter(e -> !e.getKey().isBefore(windowStart) && !e.getKey().isAfter(today))
                .map(Map.Entry::getValue)
                .toList();
        double climatology = recent.isEmpty()
                ? props.getFallbackDailyGdd()
                : recent.stream().mapToDouble(Double::doubleValue).average().orElse(props.getFallbackDailyGdd());

        LocalDate lastDataDate = dailyGdd.keySet().stream().max(LocalDate::compareTo).orElse(null);

        GrowthProjection projection = projectFromSeries(
                plantingDate, dailyGdd, today, crop.targetGdd(), climatology, lastDataDate, props.getMaxGrowthDays());

        return new GrowthProjection(
                projection.plantingDate(), projection.targetGdd(), projection.accumulatedGdd(),
                projection.progressPct(), projection.harvestDate(), projection.daysToHarvest(),
                projection.basis(), result.usedSynthetic());
    }

    /** Recomputes a parcel's harvest date / growth status in place from the latest weather. */
    public GrowthProjection refreshParcel(Parcel parcel, WeatherService weather, LocalDate today) {
        GrowthProjection proj = estimateGrowth(
                weather, parcel.getPlantingDate(), parcel.getLatitude(), parcel.getLongitude(),
                parcel.getCropType(), today);
        parcel.setEstimatedHarvestDate(proj.harvestDate());
        parcel.setHarvestBasis(proj.basis());
        if (!"harvested".equals(parcel.getStatus())) {
            if (parcel.getPlantingDate().isAfter(today)) {
                parcel.setStatus("planned");
            } else if (proj.progressPct() >= 100) {
                parcel.setStatus("mature");
            } else {
                parcel.setStatus("growing");
            }
        }
        return proj;
    }
}
