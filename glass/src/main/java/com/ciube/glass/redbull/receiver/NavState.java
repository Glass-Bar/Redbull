package com.ciube.glass.redbull.receiver;

import org.json.JSONObject;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class NavState {
    private static final Pattern DIST_PARSE_PATTERN = Pattern.compile(
            "(\\d+(?:[.,]\\d+)?)\\s*(km|m|mi|ft|yd|yds)\\b",
            Pattern.CASE_INSENSITIVE
    );

    public final boolean active;
    public final String maneuver;
    public final int roundaboutExit;
    public final String distance;
    public final String instruction;
    public final String eta;

    public NavState(
            boolean active,
            String maneuver,
            int roundaboutExit,
            String distance,
            String instruction,
            String eta
    ) {
        this.active = active;
        this.maneuver = maneuver != null ? maneuver : "UNKNOWN";
        this.roundaboutExit = roundaboutExit;
        this.distance = distance != null ? distance : "";
        this.instruction = instruction != null ? instruction : "";
        this.eta = eta != null ? eta : "";
    }

    public static NavState idle() {
        return new NavState(false, "UNKNOWN", 0, "", "Waiting for Maps...", "");
    }

    public static NavState fromJson(String json) {
        try {
            JSONObject obj = new JSONObject(json);
            return new NavState(
                    obj.optBoolean("active", false),
                    obj.optString("maneuver", "UNKNOWN"),
                    obj.optInt("roundaboutExit", 0),
                    obj.optString("distance", ""),
                    obj.optString("instruction", ""),
                    obj.optString("eta", "")
            );
        } catch (Exception e) {
            return idle();
        }
    }

    public boolean sameIndication(NavState other) {
        if (other == null) return false;
        return active == other.active
                && roundaboutExit == other.roundaboutExit
                && maneuver.equals(other.maneuver)
                && instruction.equals(other.instruction);
    }

    /**
     * Parses distance string (e.g. "5.2 km", "250 m", "0.3 mi", "800 ft") into meters.
     * Returns -1 if distance cannot be parsed.
     */
    public double getDistanceMeters() {
        if (distance == null || distance.isEmpty()) return -1;
        Matcher m = DIST_PARSE_PATTERN.matcher(distance.trim());
        if (!m.find()) return -1;
        try {
            double val = Double.parseDouble(m.group(1).replace(',', '.'));
            String unit = m.group(2).toLowerCase(Locale.ROOT);
            switch (unit) {
                case "km":
                    return val * 1000.0;
                case "m":
                    return val;
                case "mi":
                    return val * 1609.34;
                case "ft":
                    return val * 0.3048;
                case "yd":
                case "yds":
                    return val * 0.9144;
                default:
                    return -1;
            }
        } catch (NumberFormatException e) {
            return -1;
        }
    }
}
