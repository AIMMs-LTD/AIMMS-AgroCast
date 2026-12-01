package com.agrocast.controller;

import com.agrocast.config.CropProfile;
import com.agrocast.dto.GrowthProjection;
import com.agrocast.dto.ParcelCreateRequest;
import com.agrocast.dto.ParcelResponse;
import com.agrocast.model.Parcel;
import com.agrocast.repository.ParcelRepository;
import com.agrocast.service.CongestionService;
import com.agrocast.service.GddEngine;
import com.agrocast.service.WeatherService;
import com.agrocast.web.NotFoundException;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/parcels")
public class ParcelController {

    private final ParcelRepository parcelRepo;
    private final GddEngine gddEngine;
    private final WeatherService weatherService;
    private final CongestionService congestionService;
    private final ObjectMapper objectMapper;

    public ParcelController(ParcelRepository parcelRepo, GddEngine gddEngine, WeatherService weatherService,
                             CongestionService congestionService, ObjectMapper objectMapper) {
        this.parcelRepo = parcelRepo;
        this.gddEngine = gddEngine;
        this.weatherService = weatherService;
        this.congestionService = congestionService;
        this.objectMapper = objectMapper;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ParcelResponse registerParcel(@Valid @RequestBody ParcelCreateRequest req) {
        CropProfile resolved = CropProfile.resolve(
                req.getCropType(),
                req.getCustomCropName(),
                req.getBaseTempC(),
                req.getTargetGdd(),
                req.getYieldTPerHa()
        );

        double lat, lon;
        if (req.getLatitude() != null && req.getLongitude() != null) {
            lat = req.getLatitude();
            lon = req.getLongitude();
        } else if (req.getGeometryGeojson() != null) {
            double[] centroid = centroidOf(req.getGeometryGeojson());
            lat = centroid[0];
            lon = centroid[1];
        } else {
            throw new IllegalArgumentException("Provide latitude+longitude, or a geometryGeojson polygon");
        }

        Parcel parcel = new Parcel();
        parcel.setName(req.getName());
        parcel.setOwner(req.getOwner());
        parcel.setCropType(resolved.key());
        parcel.setCropLabel(resolved.displayName());
        parcel.setBaseTempC(resolved.tBaseC());
        parcel.setTargetGdd(resolved.targetGdd());
        parcel.setYieldTPerHa(resolved.yieldTPerHa());
        parcel.setAreaHectares(req.getAreaHectares());
        parcel.setPlantingDate(req.getPlantingDate());
        parcel.setLatitude(lat);
        parcel.setLongitude(lon);
        if (req.getGeometryGeojson() != null) {
            parcel.setGeometryGeojson(toJson(req.getGeometryGeojson()));
        }

        GrowthProjection proj = gddEngine.refreshParcel(parcel, weatherService, LocalDate.now());
        if (proj.harvestDate() == null) {
            throw new IllegalArgumentException("Could not project a harvest date for this parcel");
        }
        parcelRepo.save(parcel);
        return toResponse(parcel, proj);
    }

    @GetMapping
    public List<ParcelResponse> listParcels(
            @RequestParam(name = "status", required = false) String status,
            @RequestParam(name = "refresh", defaultValue = "true") boolean refresh
    ) {
        List<Parcel> parcels = status != null
                ? parcelRepo.findByStatus(status)
                : parcelRepo.findAllByOrderByPlantingDateAsc();

        LocalDate today = LocalDate.now();
        List<ParcelResponse> out = parcels.stream().map(p -> {
            GrowthProjection proj = gddEngine.refreshParcel(p, weatherService, today);
            return toResponse(p, proj);
        }).toList();

        if (refresh) {
            parcelRepo.saveAll(parcels);
        }
        return out;
    }

    @PostMapping("/{id}/harvest")
    public ParcelResponse markHarvested(@PathVariable(name = "id") Long id) {
        Parcel parcel = parcelRepo.findById(id).orElseThrow(() -> new NotFoundException("Parcel not found"));
        parcel.setStatus("harvested");
        GrowthProjection proj = gddEngine.estimateGrowth(
                weatherService, parcel.getPlantingDate(), parcel.getLatitude(), parcel.getLongitude(),
                GddEngine.parcelProfile(parcel), LocalDate.now());
        parcelRepo.save(parcel);
        return toResponse(parcel, proj);
    }

    @SuppressWarnings("unchecked")
    private double[] centroidOf(Map<String, Object> geojson) {
        if (!"Polygon".equals(geojson.get("type"))) {
            throw new IllegalArgumentException("geometryGeojson must be a GeoJSON Polygon");
        }
        try {
            List<List<Number>> ring = (List<List<Number>>) ((List<Object>) geojson.get("coordinates")).get(0);
            double lonSum = 0, latSum = 0;
            for (List<Number> point : ring) {
                lonSum += point.get(0).doubleValue();
                latSum += point.get(1).doubleValue();
            }
            return new double[]{latSum / ring.size(), lonSum / ring.size()};
        } catch (Exception ex) {
            throw new IllegalArgumentException("Malformed GeoJSON polygon");
        }
    }

    private String toJson(Map<String, Object> value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (Exception ex) {
            throw new IllegalArgumentException("Could not serialize geometryGeojson");
        }
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> fromJson(String json) {
        if (json == null) return null;
        try {
            return objectMapper.readValue(json, Map.class);
        } catch (Exception ex) {
            return null;
        }
    }

    private ParcelResponse toResponse(Parcel p, GrowthProjection proj) {
        String label = (p.getCropLabel() != null && !p.getCropLabel().isBlank())
                ? p.getCropLabel()
                : CropProfile.get(p.getCropType()).displayName();
        return new ParcelResponse(
                p.getId(), p.getName(), p.getOwner(), p.getCropType(), label, p.getAreaHectares(),
                p.getPlantingDate(), p.getLatitude(), p.getLongitude(), fromJson(p.getGeometryGeojson()),
                p.getEstimatedHarvestDate(), p.getHarvestBasis(), p.getStatus(),
                proj.accumulatedGdd(), proj.targetGdd(), proj.progressPct(), proj.daysToHarvest(),
                Math.round(congestionService.parcelTonnage(p) * 100.0) / 100.0);
    }
}