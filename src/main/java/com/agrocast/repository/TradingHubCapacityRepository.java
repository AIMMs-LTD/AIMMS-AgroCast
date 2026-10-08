package com.agrocast.repository;

import com.agrocast.model.TradingHubCapacity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface TradingHubCapacityRepository extends JpaRepository<TradingHubCapacity, Long> {
    Optional<TradingHubCapacity> findByHubName(String hubName);
}
