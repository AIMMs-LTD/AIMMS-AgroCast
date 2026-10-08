package com.agrocast.service;

import com.agrocast.config.AppProperties;
import com.agrocast.model.DailyWeatherLog;
import com.agrocast.repository.DailyWeatherLogRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;

/**
 * Open-Meteo weather pipeline with DB caching, no API key needed.
 *
 * Data sources:
 *   - Archive API (ERA5 reanalysis)  -> confirmed past days (lags real time ~5 days)
 *   - Forecast API                   -> the last few days + up to 16 days ahead
 *
 * Strategy for a requested [start, end] range:
 *   1. Read whatever is already cached in daily_weather_log.
 *   2. Re-fetch only missing days, plus *forecast* rows that are stale (older than the TTL, or
 *      old enough that the archive now has the confirmed value).
 *   3. If the network/API fails, optionally fall back to deterministic *synthetic* climatology
 *      so the prototype keeps working offline (flagged via usedSynthetic).
 *
 * Coordinates are rounded to 2 decimals (~1.1 km) for the cache key.
 */
@Service
public class WeatherService {

    private static final Logger log = LoggerFactory.getLogger(WeatherService.class);

    public record DailyTemp(LocalDate date, double tMax, double tMin, String source) {}
    public record WeatherResult(List<DailyTemp> temps, boolean usedSynthetic) {
        public static WeatherResult empty() { return new WeatherResult(List.of(), false); }
    }

    private final AppProperties props;
    private final DailyWeatherLogRepository repo;
    private final RestClient restClient;

    public WeatherService(AppProperties props, DailyWeatherLogRepository repo) {
        this.props = props;
        this.repo = repo;
        this.restClient = RestClient.builder().build();
    }

    public String getMode() { return props.getWeatherMode(); }

    public WeatherResult getDailyTemperatures(double latitude, double longitude, LocalDate start, LocalDate end, LocalDate today) {
        LocalDate clippedEnd = minDate(end, today.plusDays(props.getForecastHorizonDays()));
        if (start.isAfter(clippedEnd)) {
            return WeatherResult.empty();
        }

        if ("synthetic".equals(props.getWeatherMode())) {
            List<DailyTemp> temps = new ArrayList<>();
            for (LocalDate d = start; !d.isAfter(clippedEnd); d = d.plusDays(1)) {
                temps.add(synthetic(latitude, d));
            }
            return new WeatherResult(temps, true);
        }

        double klat = round2(latitude), klon = round2(longitude);
        Map<LocalDate, DailyWeatherLog> cached = loadCache(klat, klon, start, clippedEnd);
        LocalDateTime now = LocalDateTime.now();

        List<LocalDate> missing = new ArrayList<>();
        for (LocalDate d = start; !d.isAfter(clippedEnd); d = d.plusDays(1)) {
            DailyWeatherLog row = cached.get(d);
            if (row == null || isStale(row, today, now)) {
                missing.add(d);
            }
        }
        if (!missing.isEmpty()) {
            fetchAndCache(klat, klon, missing, today);
            cached = loadCache(klat, klon, start, clippedEnd);
        }

        Map<LocalDate, DailyTemp> out = new TreeMap<>();
        for (Map.Entry<LocalDate, DailyWeatherLog> e : cached.entrySet()) {
            DailyWeatherLog r = e.getValue();
            out.put(e.getKey(), new DailyTemp(e.getKey(), r.getTMax(), r.getTMin(), r.getSource()));
        }
        boolean usedSynthetic = false;
        if (props.isWeatherFallbackSynthetic()) {
            for (LocalDate d = start; !d.isAfter(clippedEnd); d = d.plusDays(1)) {
                if (!out.containsKey(d)) {
                    out.put(d, synthetic(latitude, d));
                    usedSynthetic = true;
                }
            }
            if (usedSynthetic) {
                log.warn("Open-Meteo unavailable for ({}, {}); synthetic weather filled the gaps", klat, klon);
            }
        }
        return new WeatherResult(new ArrayList<>(out.values()), usedSynthetic);
    }

    // ----------------------------------------------------------------- caching
    private Map<LocalDate, DailyWeatherLog> loadCache(double lat, double lon, LocalDate start, LocalDate end) {
        Map<LocalDate, DailyWeatherLog> map = new HashMap<>();
        for (DailyWeatherLog row : repo.findByLatitudeAndLongitudeAndDateBetween(lat, lon, start, end)) {
            map.put(row.getDate(), row);
        }
        return map;
    }

    private boolean isStale(DailyWeatherLog row, LocalDate today, LocalDateTime now) {
        if (!"forecast".equals(row.getSource())) {
            return false; // archive rows are final
        }
        boolean archivedNow = !row.getDate().isAfter(today.minusDays(props.getArchiveLagDays()));
        boolean expired = ChronoUnit.HOURS.between(row.getFetchedAt(), now) > props.getWeatherCacheTtlHours();
        return archivedNow || expired;
    }

    private void fetchAndCache(double lat, double lon, List<LocalDate> missing, LocalDate today) {
        LocalDate cutoff = today.minusDays(props.getArchiveLagDays());
        List<LocalDate> archiveDays = missing.stream().filter(d -> !d.isAfter(cutoff)).toList();
        List<LocalDate> forecastDays = missing.stream().filter(d -> d.isAfter(cutoff)).toList();

        if (!archiveDays.isEmpty()) {
            tryFetchSegment(props.getOpenMeteoArchiveUrl(), lat, lon, archiveDays, "archive");
        }
        if (!forecastDays.isEmpty()) {
            tryFetchSegment(props.getOpenMeteoForecastUrl(), lat, lon, forecastDays, "forecast");
        }
    }

    private void tryFetchSegment(String url, double lat, double lon, List<LocalDate> days, String source) {
        LocalDate start = days.stream().min(LocalDate::compareTo).orElseThrow();
        LocalDate end = days.stream().max(LocalDate::compareTo).orElseThrow();
        try {
            List<Object[]> rows = callOpenMeteo(url, lat, lon, start, end);
            upsert(lat, lon, rows, source);
        } catch (Exception ex) {
            log.warn("Open-Meteo {} request failed: {}", source, ex.getMessage());
        }
    }

    @SuppressWarnings("unchecked")
    private List<Object[]> callOpenMeteo(String url, double lat, double lon, LocalDate start, LocalDate end) {
        String uri = url + "?latitude=" + lat + "&longitude=" + lon
                + "&start_date=" + start + "&end_date=" + end
                + "&daily=temperature_2m_max,temperature_2m_min&timezone=" + props.getTimezone();

        Map<String, Object> body = restClient.get().uri(uri).retrieve().body(Map.class);
        if (body == null || !body.containsKey("daily")) {
            throw new IllegalStateException("Open-Meteo response missing 'daily' block");
        }
        Map<String, Object> daily = (Map<String, Object>) body.get("daily");
        List<String> dates = (List<String>) daily.get("time");
        List<Object> tmax = (List<Object>) daily.get("temperature_2m_max");
        List<Object> tmin = (List<Object>) daily.get("temperature_2m_min");

        List<Object[]> out = new ArrayList<>();
        for (int i = 0; i < dates.size(); i++) {
            Object maxV = tmax.get(i), minV = tmin.get(i);
            if (maxV == null || minV == null) {
                continue; // Open-Meteo returns null for not-yet-available days
            }
            out.add(new Object[]{LocalDate.parse(dates.get(i)), ((Number) maxV).doubleValue(), ((Number) minV).doubleValue()});
        }
        return out;
    }

    private void upsert(double lat, double lon, List<Object[]> rows, String source) {
        LocalDateTime now = LocalDateTime.now();
        for (Object[] r : rows) {
            LocalDate day = (LocalDate) r[0];
            double tmax = (double) r[1], tmin = (double) r[2];
            double gdd = Math.round(GddEngine.computeDailyGdd(tmax, tmin, 4.4) * 100.0) / 100.0;
            DailyWeatherLog row = repo.findByLatitudeAndLongitudeAndDate(lat, lon, day).orElseGet(DailyWeatherLog::new);
            row.setDate(day);
            row.setLatitude(lat);
            row.setLongitude(lon);
            row.setTMax(tmax);
            row.setTMin(tmin);
            row.setCalculatedGdd(gdd);
            row.setSource(source);
            row.setFetchedAt(now);
            repo.save(row);
        }
    }

    // --------------------------------------------------------------- synthetic
    /**
     * Deterministic, plausible highland (~2,000 m, Atok/Buguias) daily temperatures.
     * Mean ~15.5 C with a mild seasonal swing, +/-5.5 C diurnal half-range, day-seeded noise.
     * Used for offline development, seeding and tests -- never for real advisories.
     */
    private DailyTemp synthetic(double latitude, LocalDate day) {
        int doy = day.getDayOfYear();
        double mean = 15.5 + 2.0 * Math.sin(2 * Math.PI * (doy - 60) / 365.25);
        long seed = day.toEpochDay() * 1000 + Math.round(latitude * 100);
        Random rng = new Random(seed);
        double shift = rng.nextGaussian();
        double halfRange = 5.5 + rng.nextGaussian() * 0.5;
        double tmax = Math.round((mean + shift + halfRange) * 10.0) / 10.0;
        double tmin = Math.round((mean + shift - halfRange) * 10.0) / 10.0;
        return new DailyTemp(day, tmax, tmin, "synthetic");
    }

    private static double round2(double v) { return Math.round(v * 100.0) / 100.0; }
    private static LocalDate minDate(LocalDate a, LocalDate b) { return a.isBefore(b) ? a : b; }
}
