package com.agrocast.config;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public record CropProfile(
        String key,
        String displayName,
        double tBaseC,
        double targetGdd,
        double yieldTPerHa
) {
    public static final double DEFAULT_CUSTOM_BASE_TEMP_C = 5.0;
    public static final double DEFAULT_CUSTOM_TARGET_GDD = 1200.0;
    public static final double DEFAULT_CUSTOM_YIELD_T_PER_HA = 15.0;

    public static final CropProfile CABBAGE = new CropProfile(
            "cabbage", "Cabbage", 4.4, 1200.0, 18.0
    );
    public static final CropProfile WOMBOK = new CropProfile(
            "wombok", "Wombok (Chinese Cabbage)", 4.4, 1100.0, 22.0
    );
    public static final CropProfile POTATO = new CropProfile(
            "potato", "Potato", 7.0, 1450.0, 16.0
    );
    public static final CropProfile CARROT = new CropProfile(
            "carrot", "Carrot", 5.0, 1300.0, 15.0
    );

    private static final Map<String, CropProfile> PROFILES = new LinkedHashMap<>();

    static {
        register(CABBAGE);
        register(WOMBOK);
        register(POTATO);
        register(CARROT);
    }

    private static void register(CropProfile profile) {
        PROFILES.put(profile.key().toLowerCase(Locale.ROOT), profile);
    }

    public static CropProfile get(String cropType) {
        if (cropType == null || cropType.isBlank()) {
            return CABBAGE;
        }
        String normalized = cropType.trim().toLowerCase(Locale.ROOT);
        if ("others".equals(normalized) || "other".equals(normalized) || "custom".equals(normalized)) {
            return new CropProfile(
                    "others",
                    "Others",
                    DEFAULT_CUSTOM_BASE_TEMP_C,
                    DEFAULT_CUSTOM_TARGET_GDD,
                    DEFAULT_CUSTOM_YIELD_T_PER_HA
            );
        }
        CropProfile found = PROFILES.get(normalized);
        if (found == null) {
            throw new IllegalArgumentException("Unsupported crop type: " + cropType);
        }
        return found;
    }

    public static CropProfile resolve(
            String cropType,
            String customCropName,
            Double baseTempC,
            Double targetGdd,
            Double yieldTPerHa
    ) {
        String normalized = (cropType == null || cropType.isBlank())
                ? "cabbage"
                : cropType.trim().toLowerCase(Locale.ROOT);

        if ("others".equals(normalized) || "other".equals(normalized) || "custom".equals(normalized)) {
            if (customCropName == null || customCropName.isBlank()) {
                throw new IllegalArgumentException("Custom crop name is required when cropType is 'others'");
            }
            validateOptional(baseTempC, targetGdd, yieldTPerHa);
            return new CropProfile(
                    "others",
                    customCropName.trim(),
                    baseTempC != null ? baseTempC : DEFAULT_CUSTOM_BASE_TEMP_C,
                    targetGdd != null ? targetGdd : DEFAULT_CUSTOM_TARGET_GDD,
                    yieldTPerHa != null ? yieldTPerHa : DEFAULT_CUSTOM_YIELD_T_PER_HA
            );
        }

        CropProfile base = get(normalized);
        return new CropProfile(
                base.key(),
                base.displayName(),
                baseTempC != null ? baseTempC : base.tBaseC(),
                targetGdd != null ? targetGdd : base.targetGdd(),
                yieldTPerHa != null ? yieldTPerHa : base.yieldTPerHa()
        );
    }

    private static void validateOptional(Double baseTempC, Double targetGdd, Double yieldTPerHa) {
        if (baseTempC != null && (Double.isNaN(baseTempC) || Double.isInfinite(baseTempC) || baseTempC < -20.0 || baseTempC > 40.0)) {
            throw new IllegalArgumentException("baseTempC must be between -20 and 40");
        }
        if (targetGdd != null && (Double.isNaN(targetGdd) || Double.isInfinite(targetGdd) || targetGdd <= 0.0)) {
            throw new IllegalArgumentException("targetGdd must be positive");
        }
        if (yieldTPerHa != null && (Double.isNaN(yieldTPerHa) || Double.isInfinite(yieldTPerHa) || yieldTPerHa <= 0.0)) {
            throw new IllegalArgumentException("yieldTPerHa must be positive");
        }
    }

    public static List<CropProfile> valuesList() {
        return List.copyOf(PROFILES.values());
    }
}