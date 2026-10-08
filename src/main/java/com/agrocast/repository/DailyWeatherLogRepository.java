package com.agrocast.repository;

import com.agrocast.model.DailyWeatherLog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface DailyWeatherLogRepository extends JpaRepository<DailyWeatherLog, Long> {
    List<DailyWeatherLog> findByLatitudeAndLongitudeAndDateBetween(
            double latitude, double longitude, LocalDate start, LocalDate end);

    Optional<DailyWeatherLog> findByLatitudeAndLongitudeAndDate(
            double latitude, double longitude, LocalDate date);
}
