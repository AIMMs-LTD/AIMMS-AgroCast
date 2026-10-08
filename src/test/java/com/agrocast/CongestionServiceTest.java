package com.agrocast;

import com.agrocast.config.AppProperties;
import com.agrocast.dto.CongestionForecastResponse;
import com.agrocast.model.AlertStatus;
import com.agrocast.model.Parcel;
import com.agrocast.service.CongestionService;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class CongestionServiceTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 9, 28);
    private final CongestionService service = new CongestionService(new AppProperties());

    private Parcel parcel(double areaHa, int harvestOffsetDays, String status) {
        Parcel p = new Parcel();
        p.setCropType("cabbage");
        p.setAreaHectares(areaHa);
        p.setEstimatedHarvestDate(TODAY.plusDays(harvestOffsetDays));
        p.setStatus(status);
        return p;
    }

    @Test
    void congestionIndexAndAlertThreshold() {
        // 20 ha * 18 t/ha = 360 t inside one week vs 300 t capacity -> CI 1.2 exactly (not > 1.2)
        CongestionForecastResponse fc = service.buildForecast(
                List.of(parcel(20, 2, "growing")), "X", 300, TODAY, 14);
        assertThat(fc.daily().get(0).congestionIndex()).isCloseTo(1.2, within(1e-9));
        assertThat(fc.daily().get(0).alertStatus()).isEqualTo(AlertStatus.WARNING);

        // a bit more tips it over 1.2
        CongestionForecastResponse fc2 = service.buildForecast(
                List.of(parcel(21, 2, "growing")), "X", 300, TODAY, 14);
        assertThat(fc2.daily().get(0).alertStatus()).isEqualTo(AlertStatus.HIGH_GLUT);
        assertThat(fc2.summary().firstHighGlutDate()).isEqualTo(TODAY);
    }

    @Test
    void harvestedAndOverdueHandling() {
        List<Parcel> parcels = List.of(
                parcel(10, 3, "harvested"),
                parcel(10, -5, "mature"));
        CongestionForecastResponse fc = service.buildForecast(parcels, "X", 300, TODAY, 14);
        assertThat(fc.summary().overdueTons()).isEqualTo(180.0); // only the un-harvested overdue parcel counts
        assertThat(fc.daily().get(0).harvestTonsToday()).isEqualTo(180.0);

        CongestionForecastResponse fc2 = service.buildForecast(parcels, "X", 300, TODAY, 14, false);
        assertThat(fc2.summary().activeParcels()).isEqualTo(0);
    }

    @Test
    void weeklyBucketsDoNotOverlap() {
        List<Parcel> parcels = List.of(parcel(1, 0, "growing"), parcel(1, 6, "growing"), parcel(1, 7, "growing"));
        CongestionForecastResponse fc = service.buildForecast(parcels, "X", 300, TODAY, 14);
        assertThat(fc.weeklyBuckets()).extracting("parcelCount").containsExactly(2, 1);
    }
}
