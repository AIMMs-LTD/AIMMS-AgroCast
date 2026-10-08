package com.agrocast.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.*;

import java.time.LocalDate;
import java.util.Map;

/**
 * Registration payload. Either (latitude + longitude) or geometryGeojson (a GeoJSON Polygon,
 * whose vertex-mean centroid is then used) must be supplied -- checked in ParcelController
 * since Bean Validation alone can't express "one of these two groups is required" cleanly.
 */
public class ParcelCreateRequest {

    @NotBlank
    private String name;

    @NotBlank
    private String owner;

    private String cropType = "cabbage";

    @Positive
    @DecimalMax("1000") // @Max/@Min only support integer types in Bean Validation; DecimalMax covers double
    private double areaHectares;

    @NotNull
    private LocalDate plantingDate;

    @DecimalMin("-90") @DecimalMax("90")
    private Double latitude;

    @DecimalMin("-180") @DecimalMax("180")
    private Double longitude;

    @JsonProperty("geometryGeojson")
    private Map<String, Object> geometryGeojson;

    public String getName() { return name; }
    public void setName(String name) { this.name = name; }

    public String getOwner() { return owner; }
    public void setOwner(String owner) { this.owner = owner; }

    public String getCropType() { return cropType; }
    public void setCropType(String cropType) { this.cropType = cropType; }

    public double getAreaHectares() { return areaHectares; }
    public void setAreaHectares(double areaHectares) { this.areaHectares = areaHectares; }

    public LocalDate getPlantingDate() { return plantingDate; }
    public void setPlantingDate(LocalDate plantingDate) { this.plantingDate = plantingDate; }

    public Double getLatitude() { return latitude; }
    public void setLatitude(Double latitude) { this.latitude = latitude; }

    public Double getLongitude() { return longitude; }
    public void setLongitude(Double longitude) { this.longitude = longitude; }

    public Map<String, Object> getGeometryGeojson() { return geometryGeojson; }
    public void setGeometryGeojson(Map<String, Object> geometryGeojson) { this.geometryGeojson = geometryGeojson; }
}
