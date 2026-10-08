package com.agrocast.model;

import jakarta.persistence.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Cache of daily temperatures per grid point (lat/lon rounded to 2 decimals).
 * The GDD engine always recomputes GDD using the parcel's own crop profile; calculatedGdd here
 * is stored using the default crop (cabbage) for convenient inspection only.
 */
@Entity
@Table(name = "daily_weather_log",
        uniqueConstraints = @UniqueConstraint(name = "uq_weather_day_point", columnNames = {"date", "latitude", "longitude"}))
public class DailyWeatherLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "date")
    private LocalDate date;

    private double latitude;
    private double longitude;

    @Column(name = "t_max")
    private double tMax;

    @Column(name = "t_min")
    private double tMin;

    @Column(name = "calculated_gdd")
    private double calculatedGdd;

    private String source = "archive"; // archive | forecast

    @Column(name = "fetched_at")
    private LocalDateTime fetchedAt = LocalDateTime.now();

    public Long getId() { return id; }

    public LocalDate getDate() { return date; }
    public void setDate(LocalDate date) { this.date = date; }

    public double getLatitude() { return latitude; }
    public void setLatitude(double latitude) { this.latitude = latitude; }

    public double getLongitude() { return longitude; }
    public void setLongitude(double longitude) { this.longitude = longitude; }

    public double getTMax() { return tMax; }
    public void setTMax(double tMax) { this.tMax = tMax; }

    public double getTMin() { return tMin; }
    public void setTMin(double tMin) { this.tMin = tMin; }

    public double getCalculatedGdd() { return calculatedGdd; }
    public void setCalculatedGdd(double calculatedGdd) { this.calculatedGdd = calculatedGdd; }

    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }

    public LocalDateTime getFetchedAt() { return fetchedAt; }
    public void setFetchedAt(LocalDateTime fetchedAt) { this.fetchedAt = fetchedAt; }
}
