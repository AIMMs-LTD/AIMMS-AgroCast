package com.agrocast.service;

import com.agrocast.config.AppProperties;
import com.agrocast.config.CropProfile;
import com.agrocast.dto.*;
import com.agrocast.model.AlertStatus;
import com.agrocast.model.Parcel;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.*;

/**
 * Supply Congestion Index (CI) service.
 *
 * For any 7-day rolling window w:
 *     Projected_Volume_w = sum(area_ha * yield_t_per_ha) for parcels harvesting in w
 *     CI_w = Projected_Volume_w / weekly_hub_capacity
 *     CI > 1.20 -> HIGH_GLUT   1.00 < CI <= 1.20 -> WARNING   else NORMAL
 *
 * One window is evaluated for every day D in the horizon: [D, D+6] (a "sliding" view, so a
 * cluster never gets hidden by falling across two calendar-week buckets). Two non-overlapping
 * weekly buckets are also returned for simpler dashboards. Mature-but-unharvested parcels
 * (harvest date already passed) are folded into day 0 as "overdue" standing crop.
 *
 * Pure (no DB / network) so it is trivial to unit test.
 */
@Service
public class CongestionService {

    private static final int WINDOW_DAYS = 7;

    private final AppProperties props;

    public CongestionService(AppProperties props) {
        this.props = props;
    }

    public double parcelTonnage(Parcel p) {
        return p.getAreaHectares() * CropProfile.get(p.getCropType()).yieldTPerHa();
    }

    public AlertStatus classify(double ci) {
        if (ci > props.getHighGlutThreshold()) return AlertStatus.HIGH_GLUT;
        if (ci > props.getWarningThreshold()) return AlertStatus.WARNING;
        return AlertStatus.NORMAL;
    }

    public CongestionForecastResponse buildForecast(
            List<Parcel> parcels, String hubName, double weeklyCapacityTons, LocalDate today, int horizonDays
    ) {
        return buildForecast(parcels, hubName, weeklyCapacityTons, today, horizonDays, true);
    }

    public CongestionForecastResponse buildForecast(
            List<Parcel> parcels, String hubName, double weeklyCapacityTons, LocalDate today, int horizonDays,
            boolean includeOverdue
    ) {
        if (weeklyCapacityTons <= 0) {
            throw new IllegalArgumentException("weeklyCapacityTons must be positive");
        }

        Map<LocalDate, Double> tonsByDay = new HashMap<>();
        Map<LocalDate, Integer> countByDay = new HashMap<>();
        double overdueTons = 0.0;
        int active = 0;
        LocalDate lastNeededDay = today.plusDays(horizonDays + WINDOW_DAYS - 2L);

        for (Parcel p : parcels) {
            if ("harvested".equals(p.getStatus()) || p.getEstimatedHarvestDate() == null) {
                continue;
            }
            double tons = parcelTonnage(p);
            LocalDate day = p.getEstimatedHarvestDate();
            if (day.isBefore(today)) {
                if (!includeOverdue) continue;
                overdueTons += tons;
                day = today;
            }
            if (day.isAfter(lastNeededDay)) continue;
            tonsByDay.merge(day, tons, Double::sum);
            countByDay.merge(day, 1, Integer::sum);
            active++;
        }

        // ---- sliding 7-day window starting at each day of the horizon ----
        List<DailyForecastPoint> daily = new ArrayList<>();
        for (int offset = 0; offset < horizonDays; offset++) {
            LocalDate d = today.plusDays(offset);
            double[] tot = windowTotals(tonsByDay, countByDay, d, WINDOW_DAYS);
            double ci = tot[0] / weeklyCapacityTons;
            daily.add(new DailyForecastPoint(
                    d, round2(tonsByDay.getOrDefault(d, 0.0)), d, d.plusDays(WINDOW_DAYS - 1),
                    round2(tot[0]), (int) tot[1], weeklyCapacityTons, round3(ci), classify(ci)));
        }

        // ---- non-overlapping weekly buckets ----
        List<WeeklyBucket> buckets = new ArrayList<>();
        int numBuckets = (horizonDays + WINDOW_DAYS - 1) / WINDOW_DAYS;
        for (int w = 0; w < numBuckets; w++) {
            LocalDate start = today.plusDays((long) w * WINDOW_DAYS);
            int length = Math.min(WINDOW_DAYS, horizonDays - w * WINDOW_DAYS);
            double[] tot = windowTotals(tonsByDay, countByDay, start, length);
            double ci = tot[0] / weeklyCapacityTons;
            buckets.add(new WeeklyBucket(
                    "Week " + (w + 1), start, start.plusDays(length - 1L),
                    round2(tot[0]), weeklyCapacityTons, round3(ci), (int) tot[1], classify(ci)));
        }

        // ---- summary ----
        DailyForecastPoint peak = daily.stream()
                .max(Comparator.comparingDouble(DailyForecastPoint::congestionIndex))
                .orElse(null);
        List<DailyForecastPoint> glutDays = daily.stream()
                .filter(p -> p.alertStatus() == AlertStatus.HIGH_GLUT)
                .toList();

        CongestionSummary summary = new CongestionSummary(
                peak != null ? peak.congestionIndex() : 0.0,
                peak != null ? peak.windowStart() : null,
                glutDays.size(),
                glutDays.isEmpty() ? null : glutDays.get(0).date(),
                round2(overdueTons),
                active,
                peak != null ? classify(peak.congestionIndex()) : AlertStatus.NORMAL);

        return new CongestionForecastResponse(
                today, hubName, weeklyCapacityTons, horizonDays, props.getHighGlutThreshold(),
                summary, buckets, daily);
    }

    /** returns {totalTons, parcelCount} for the window [start, start+days) */
    private double[] windowTotals(Map<LocalDate, Double> tonsByDay, Map<LocalDate, Integer> countByDay, LocalDate start, int days) {
        double tons = 0;
        int count = 0;
        for (int i = 0; i < days; i++) {
            LocalDate d = start.plusDays(i);
            tons += tonsByDay.getOrDefault(d, 0.0);
            count += countByDay.getOrDefault(d, 0);
        }
        return new double[]{tons, count};
    }

    private static double round2(double v) { return Math.round(v * 100.0) / 100.0; }
    private static double round3(double v) { return Math.round(v * 1000.0) / 1000.0; }
}
