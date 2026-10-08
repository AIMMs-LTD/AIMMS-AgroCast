package com.agrocast.model;

import jakarta.persistence.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** A registered farm plot. */
@Entity
@Table(name = "parcel")
public class Parcel {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String name;
    private String owner;

    @Column(name = "crop_type")
    private String cropType = "cabbage";

    @Column(name = "area_hectares")
    private double areaHectares;

    @Column(name = "planting_date")
    private LocalDate plantingDate;

    private double latitude;
    private double longitude;

    @Column(name = "geometry_geojson", length = 4000)
    private String geometryGeojson; // optional GeoJSON Polygon, stored as text

    @Column(name = "estimated_harvest_date")
    private LocalDate estimatedHarvestDate;

    @Column(name = "harvest_basis")
    private String harvestBasis; // observed_forecast | climatology

    private String status = "growing"; // planned | growing | mature | harvested

    @Column(name = "created_at")
    private LocalDateTime createdAt = LocalDateTime.now();

    // ---- getters / setters ----
    public Long getId() { return id; }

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

    public double getLatitude() { return latitude; }
    public void setLatitude(double latitude) { this.latitude = latitude; }

    public double getLongitude() { return longitude; }
    public void setLongitude(double longitude) { this.longitude = longitude; }

    public String getGeometryGeojson() { return geometryGeojson; }
    public void setGeometryGeojson(String geometryGeojson) { this.geometryGeojson = geometryGeojson; }

    public LocalDate getEstimatedHarvestDate() { return estimatedHarvestDate; }
    public void setEstimatedHarvestDate(LocalDate d) { this.estimatedHarvestDate = d; }

    public String getHarvestBasis() { return harvestBasis; }
    public void setHarvestBasis(String harvestBasis) { this.harvestBasis = harvestBasis; }

    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }

    public LocalDateTime getCreatedAt() { return createdAt; }
}
