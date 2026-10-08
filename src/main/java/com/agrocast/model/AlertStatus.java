package com.agrocast.model;

public enum AlertStatus {
    NORMAL,
    WARNING,     // 1.0 < CI <= 1.2 : at/over capacity
    HIGH_GLUT    // CI > 1.2       : trigger alert
}
