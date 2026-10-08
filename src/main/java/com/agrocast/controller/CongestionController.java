package com.agrocast.controller;

import com.agrocast.dto.CongestionForecastResponse;
import com.agrocast.dto.HubRequest;
import com.agrocast.dto.HubResponse;
import com.agrocast.model.Parcel;
import com.agrocast.model.TradingHubCapacity;
import com.agrocast.repository.ParcelRepository;
import com.agrocast.repository.TradingHubCapacityRepository;
import com.agrocast.service.CongestionService;
import com.agrocast.service.GddEngine;
import com.agrocast.service.WeatherService;
import com.agrocast.web.NotFoundException;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api")
public class CongestionController {

    private final TradingHubCapacityRepository hubRepo;
    private final ParcelRepository parcelRepo;
    private final CongestionService congestionService;
    private final GddEngine gddEngine;
    private final WeatherService weatherService;

    public CongestionController(TradingHubCapacityRepository hubRepo, ParcelRepository parcelRepo,
                                 CongestionService congestionService, GddEngine gddEngine, WeatherService weatherService) {
        this.hubRepo = hubRepo;
        this.parcelRepo = parcelRepo;
        this.congestionService = congestionService;
        this.gddEngine = gddEngine;
        this.weatherService = weatherService;
    }

    @PostMapping("/hubs")
    @ResponseStatus(HttpStatus.CREATED)
    public HubResponse createHub(@Valid @RequestBody HubRequest req) {
        if (hubRepo.findByHubName(req.getHubName()).isPresent()) {
            throw new IllegalStateException("A hub with this name already exists");
        }
        TradingHubCapacity hub = new TradingHubCapacity();
        hub.setHubName(req.getHubName());
        hub.setWeeklyAbsorptionLimitTons(req.getWeeklyAbsorptionLimitTons());
        hubRepo.save(hub);
        return new HubResponse(hub.getId(), hub.getHubName(), hub.getWeeklyAbsorptionLimitTons());
    }

    @GetMapping("/hubs")
    public List<HubResponse> listHubs() {
        return hubRepo.findAll().stream()
                .map(h -> new HubResponse(h.getId(), h.getHubName(), h.getWeeklyAbsorptionLimitTons()))
                .toList();
    }

    /**
     * 14-day forward view: daily/weekly projected harvest tonnage vs hub capacity + glut alert status.
     * Prototype assumption: every registered parcel supplies the selected hub.
     */
    @GetMapping("/congestion-forecast")
    public CongestionForecastResponse congestionForecast(
            @RequestParam(name = "hubName", required = false) String hubName,
            @RequestParam(name = "horizonDays", defaultValue = "14") int horizonDays,
            @RequestParam(name = "refresh", defaultValue = "false") boolean refresh
    ) {
        TradingHubCapacity hub = (hubName != null ? hubRepo.findByHubName(hubName) : hubRepo.findAll().stream().findFirst())
                .orElseThrow(() -> new NotFoundException("Trading hub not found. Create one via POST /api/hubs"));

        List<Parcel> parcels = parcelRepo.findByStatusNot("harvested");
        LocalDate today = LocalDate.now();
        if (refresh) {
            for (Parcel p : parcels) {
                gddEngine.refreshParcel(p, weatherService, today);
            }
            parcelRepo.saveAll(parcels);
        }

        return congestionService.buildForecast(parcels, hub.getHubName(), hub.getWeeklyAbsorptionLimitTons(), today, horizonDays);
    }
}
