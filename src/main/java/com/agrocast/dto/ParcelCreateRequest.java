package com.agrocast.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.*;

import java.time.LocalDate;
import java.util.Map;

public class ParcelCreateRequest {

    @NotBlank
    private String name;

    @NotBlank
    private String owner;

    private String cropType = "cabbage";

    private String customCropName;

    @DecimalMin("-20") @DecimalMax("40")
    private Double baseTempC;

    @Positive
    private Double targetGdd;

    @Positive
    private Double yieldTPerHa;

    @Positive
    @DecimalMax("1000")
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

    public String getCustomCropName() { return customCropName; }
    public void setCustomCropName(String customCropName) { this.customCropName = customCropName; }

    public Double getBaseTempC() { return baseTempC; }
    public void setBaseTempC(Double baseTempC) { this.baseTempC = baseTempC; }

    public Double getTargetGdd() { return targetGdd; }
    public void setTargetGdd(Double targetGdd) { this.targetGdd = targetGdd; }

    public Double getYieldTPerHa() { return yieldTPerHa; }
    public void setYieldTPerHa(Double yieldTPerHa) { this.yieldTPerHa = yieldTPerHa; }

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