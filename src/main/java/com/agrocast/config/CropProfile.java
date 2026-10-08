package com.agrocast.config;

import java.util.Map;

/**
 * Thermal-time parameters for one crop. Add more crops in {@link #PROFILES} below without
 * touching any service code.
 */
public record CropProfile(
        String key,
        String displayName,
        double tBaseC,        // base temperature below which no growth occurs
        double targetGdd,     // cumulative GDD required for harvest maturity
        double yieldTPerHa    // average marketable yield
) {
    public static final Map<String, CropProfile> PROFILES = Map.of(
            "cabbage", new CropProfile("cabbage", "Highland Cabbage (Brassica oleracea)", 4.4, 1200.0, 18.0)
    );

    public static CropProfile get(String cropType) {
        CropProfile profile = PROFILES.get(cropType == null ? null : cropType.toLowerCase());
        if (profile == null) {
            throw new IllegalArgumentException(
                    "Unsupported crop_type '" + cropType + "'. Supported: " + PROFILES.keySet());
        }
        return profile;
    }
}
