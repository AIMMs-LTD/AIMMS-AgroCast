package com.agrocast;

import com.agrocast.config.AppProperties;
import com.agrocast.dto.GrowthProjection;
import com.agrocast.service.GddEngine;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class GddEngineTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 9, 28);
    private final GddEngine engine = new GddEngine(new AppProperties());

    @Test
    void gddFormulaClampsBelowBaseToZero() {
        assertThat(GddEngine.computeDailyGdd(20, 10, 4.4)).isCloseTo(10.6, within(1e-9));
        assertThat(GddEngine.computeDailyGdd(6, 0, 4.4)).isEqualTo(0.0);
    }

    @Test
    void harvestDateIsFirstDayCrossingTarget() {
        LocalDate planting = TODAY.minusDays(10);
        Map<LocalDate, Double> series = new HashMap<>();
        for (int i = 0; i < 40; i++) {
            series.put(planting.plusDays(i), 10.0); // flat 10 GDD/day
        }
        GrowthProjection proj = engine.projectFromSeries(planting, series, TODAY, 1200, 10.0, planting.plusDays(39), 300);

        // 1200 GDD at 10/day lands on day index 119 (the 120th day) -- beyond the series, so climatology
        assertThat(proj.harvestDate()).isEqualTo(planting.plusDays(119));
        assertThat(proj.basis()).isEqualTo("climatology");
        assertThat(proj.accumulatedGdd()).isEqualTo(110.0); // days 0..10 inclusive
        assertThat(proj.progressPct()).isCloseTo(9.2, within(0.1));
    }

    @Test
    void alreadyMatureParcelCapsProgressAt100() {
        LocalDate planting = TODAY.minusDays(150);
        GrowthProjection proj = engine.projectFromSeries(planting, Map.of(), TODAY, 1200, 10.0, null, 300);
        assertThat(proj.progressPct()).isEqualTo(100.0);
        assertThat(proj.daysToHarvest()).isLessThan(0);
    }
}
