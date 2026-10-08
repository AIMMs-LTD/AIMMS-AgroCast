package com.agrocast.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Everything tunable lives here so services stay free of magic numbers. Backed by the
 * "agrocast.*" keys in application.properties.
 */
@Component
@ConfigurationProperties(prefix = "agrocast")
public class AppProperties {

    /** live = call Open-Meteo (falls back to synthetic weather if unreachable); synthetic = never touch the network */
    private String weatherMode = "live";
    private boolean weatherFallbackSynthetic = true;
    private String openMeteoArchiveUrl = "https://archive-api.open-meteo.com/v1/archive";
    private String openMeteoForecastUrl = "https://api.open-meteo.com/v1/forecast";
    private int archiveLagDays = 7;          // ERA5 archive lags real time by ~5 days; be safe
    private int forecastHorizonDays = 14;    // Open-Meteo allows up to 16
    private int weatherCacheTtlHours = 6;    // how long cached *forecast* rows are trusted
    private String timezone = "Asia/Manila";

    private int climatologyWindowDays = 30;  // trailing days used to extrapolate beyond the forecast
    private double fallbackDailyGdd = 10.0;  // used only if no weather at all is available
    private int maxGrowthDays = 300;         // safety cap on the projection loop

    private double warningThreshold = 1.00;
    private double highGlutThreshold = 1.20; // CI > 1.20 -> High Glut Alert

    // ---- getters / setters (required for Spring's @ConfigurationProperties binding) ----
    public String getWeatherMode() { return weatherMode; }
    public void setWeatherMode(String v) { this.weatherMode = v; }

    public boolean isWeatherFallbackSynthetic() { return weatherFallbackSynthetic; }
    public void setWeatherFallbackSynthetic(boolean v) { this.weatherFallbackSynthetic = v; }

    public String getOpenMeteoArchiveUrl() { return openMeteoArchiveUrl; }
    public void setOpenMeteoArchiveUrl(String v) { this.openMeteoArchiveUrl = v; }

    public String getOpenMeteoForecastUrl() { return openMeteoForecastUrl; }
    public void setOpenMeteoForecastUrl(String v) { this.openMeteoForecastUrl = v; }

    public int getArchiveLagDays() { return archiveLagDays; }
    public void setArchiveLagDays(int v) { this.archiveLagDays = v; }

    public int getForecastHorizonDays() { return forecastHorizonDays; }
    public void setForecastHorizonDays(int v) { this.forecastHorizonDays = v; }

    public int getWeatherCacheTtlHours() { return weatherCacheTtlHours; }
    public void setWeatherCacheTtlHours(int v) { this.weatherCacheTtlHours = v; }

    public String getTimezone() { return timezone; }
    public void setTimezone(String v) { this.timezone = v; }

    public int getClimatologyWindowDays() { return climatologyWindowDays; }
    public void setClimatologyWindowDays(int v) { this.climatologyWindowDays = v; }

    public double getFallbackDailyGdd() { return fallbackDailyGdd; }
    public void setFallbackDailyGdd(double v) { this.fallbackDailyGdd = v; }

    public int getMaxGrowthDays() { return maxGrowthDays; }
    public void setMaxGrowthDays(int v) { this.maxGrowthDays = v; }

    public double getWarningThreshold() { return warningThreshold; }
    public void setWarningThreshold(double v) { this.warningThreshold = v; }

    public double getHighGlutThreshold() { return highGlutThreshold; }
    public void setHighGlutThreshold(double v) { this.highGlutThreshold = v; }
}
