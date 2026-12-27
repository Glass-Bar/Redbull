package com.ciube.glass.redbull.companion;

import com.google.gson.Gson;

import java.util.Objects;

public class NavInstruction {
    public enum Maneuver {
        STRAIGHT,
        TURN_LEFT,
        TURN_RIGHT,
        SLIGHT_LEFT,
        SLIGHT_RIGHT,
        SHARP_LEFT,
        SHARP_RIGHT,
        U_TURN,
        ROUNDABOUT,
        MERGE,
        EXIT,
        ARRIVED,
        UNKNOWN
    }

    private static final Gson GSON = new Gson();

    public boolean active;
    public String maneuver;
    public int roundaboutExit;
    public String distance;
    public String instruction;
    public String eta;
    public long timestamp;

    public NavInstruction() {
        this.active = false;
        this.maneuver = Maneuver.UNKNOWN.name();
        this.roundaboutExit = 0;
        this.distance = "";
        this.instruction = "";
        this.eta = "";
        this.timestamp = System.currentTimeMillis();
    }

    public NavInstruction(
            boolean active,
            Maneuver maneuver,
            int roundaboutExit,
            String distance,
            String instruction,
            String eta
    ) {
        this.active = active;
        this.maneuver = maneuver != null ? maneuver.name() : Maneuver.UNKNOWN.name();
        this.roundaboutExit = roundaboutExit;
        this.distance = distance != null ? distance : "";
        this.instruction = instruction != null ? instruction : "";
        this.eta = eta != null ? eta : "";
        this.timestamp = System.currentTimeMillis();
    }

    public static NavInstruction inactive() {
        return new NavInstruction(false, Maneuver.UNKNOWN, 0, "", "Navigation ended", "");
    }

    public String toJson() {
        return GSON.toJson(this);
    }

    public boolean sameContent(NavInstruction other) {
        if (other == null) return false;
        return active == other.active
                && roundaboutExit == other.roundaboutExit
                && Objects.equals(maneuver, other.maneuver)
                && Objects.equals(distance, other.distance)
                && Objects.equals(instruction, other.instruction)
                && Objects.equals(eta, other.eta);
    }
}
