package com.zyntro.api.delivery.service;

import com.zyntro.api.common.exception.AppException;
import org.springframework.http.HttpStatus;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Pure geographic validation and Haversine distance calculator for Egypt delivery zones and branches.
 */
public final class DeliveryGeoSupport {

    private static final double EARTH_RADIUS_KM = 6371.0088;
    private static final double EGYPT_MIN_LAT = 21.5;
    private static final double EGYPT_MAX_LAT = 32.0;
    private static final double EGYPT_MIN_LNG = 24.5;
    private static final double EGYPT_MAX_LNG = 37.5;

    private DeliveryGeoSupport() {
    }

    public static void validateEarthCoordinates(double lat, double lng) {
        if (!Double.isFinite(lat) || !Double.isFinite(lng)
                || lat < -90.0 || lat > 90.0
                || lng < -180.0 || lng > 180.0) {
            throw new AppException(
                    "INVALID_COORDINATES",
                    "Latitude must be between -90 and 90 and longitude between -180 and 180.",
                    HttpStatus.BAD_REQUEST
            );
        }
    }

    public static boolean isWithinEgypt(double lat, double lng) {
        return lat >= EGYPT_MIN_LAT && lat <= EGYPT_MAX_LAT
                && lng >= EGYPT_MIN_LNG && lng <= EGYPT_MAX_LNG;
    }

    public static double distanceKm(double lat1, double lng1, double lat2, double lng2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);
        double rLat1 = Math.toRadians(lat1);
        double rLat2 = Math.toRadians(lat2);

        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(rLat1) * Math.cos(rLat2) * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        double km = EARTH_RADIUS_KM * c;
        return BigDecimal.valueOf(km).setScale(2, RoundingMode.HALF_UP).doubleValue();
    }
}
