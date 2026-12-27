package com.ciube.glass.redbull.receiver;

import org.json.JSONObject;

public class NavState {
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
}
