package com.ciube.glass.redbull.companion;

import android.app.Notification;
import android.os.Bundle;
import android.service.notification.StatusBarNotification;
import android.text.TextUtils;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class MapsNotificationParser {
    private MapsNotificationParser() {}

    // Matches leading distance such as "250 m", "1.2 km", "500 ft", "0.4 mi", "150 yd"
    private static final Pattern DISTANCE_PATTERN = Pattern.compile(
            "^(\\d+(?:[.,]\\d+)?\\s*(?:km|m|mi|ft|yd|yds))\\b(?:\\s*[·\\-–—,:]\\s*|\\s+)?(.*)$",
            Pattern.CASE_INSENSITIVE
    );

    // Matches standalone distance anywhere in a short string
    private static final Pattern INLINE_DISTANCE_PATTERN = Pattern.compile(
            "\\b(\\d+(?:[.,]\\d+)?\\s*(?:km|m|mi|ft|yd|yds))\\b",
            Pattern.CASE_INSENSITIVE
    );

    // Matches roundabout exit numbers: "2nd exit", "exit 2", "2ª uscita", "uscita 2"
    private static final Pattern ROUNDABOUT_EXIT_PATTERN = Pattern.compile(
            "(?:(\\d+)(?:st|nd|rd|th|ª|°)?\\s*(?:exit|uscita|ausfahrt|sortie|salida)|(?:exit|uscita|sortie|salida)\\s*(\\d+))",
            Pattern.CASE_INSENSITIVE
    );

    public static NavInstruction parse(StatusBarNotification sbn) {
        if (sbn == null || !RedbullConstants.MAPS_PACKAGE.equals(sbn.getPackageName())) {
            return null;
        }

        Notification notification = sbn.getNotification();
        if (notification == null) {
            return null;
        }

        // Google Maps navigation notifications are ongoing (or category NAVIGATION)
        boolean isOngoing = (notification.flags & Notification.FLAG_ONGOING_EVENT) != 0
                || Notification.CATEGORY_NAVIGATION.equals(notification.category);
        if (!isOngoing) {
            return null;
        }

        Bundle extras = notification.extras;
        if (extras == null) {
            return null;
        }

        String title = charSeqToString(extras.getCharSequence(Notification.EXTRA_TITLE));
        String text = charSeqToString(extras.getCharSequence(Notification.EXTRA_TEXT));
        String bigText = charSeqToString(extras.getCharSequence(Notification.EXTRA_BIG_TEXT));
        String subText = charSeqToString(extras.getCharSequence(Notification.EXTRA_SUB_TEXT));

        String primaryLine = !TextUtils.isEmpty(title) ? title : bigText;
        String secondaryLine = !TextUtils.isEmpty(text) ? text : subText;

        if (TextUtils.isEmpty(primaryLine) && TextUtils.isEmpty(secondaryLine)) {
            return null;
        }

        String distance = "";
        String instruction = primaryLine;

        Matcher m = DISTANCE_PATTERN.matcher(primaryLine.trim());
        if (m.matches()) {
            distance = normalizeSpaces(m.group(1));
            String remainder = m.group(2) != null ? m.group(2).trim() : "";
            if (!TextUtils.isEmpty(remainder)) {
                instruction = remainder;
            } else if (!TextUtils.isEmpty(secondaryLine)) {
                instruction = secondaryLine;
            }
        } else if (!TextUtils.isEmpty(secondaryLine)) {
            Matcher secDist = DISTANCE_PATTERN.matcher(secondaryLine.trim());
            if (secDist.matches()) {
                distance = normalizeSpaces(secDist.group(1));
            } else {
                Matcher inline = INLINE_DISTANCE_PATTERN.matcher(primaryLine);
                if (inline.find()) {
                    distance = normalizeSpaces(inline.group(1));
                }
            }
        }

        // Detect maneuver from instruction/primary text first (avoiding subText ETA strings like "Arrivo 20:35")
        NavInstruction.Maneuver maneuver = detectManeuver(instruction);
        if (maneuver == NavInstruction.Maneuver.UNKNOWN && !TextUtils.isEmpty(primaryLine)) {
            maneuver = detectManeuver(primaryLine);
        }
        if (maneuver == NavInstruction.Maneuver.UNKNOWN && !TextUtils.isEmpty(bigText)) {
            maneuver = detectManeuver(bigText);
        }
        if (maneuver == NavInstruction.Maneuver.UNKNOWN && !TextUtils.isEmpty(text)) {
            maneuver = detectManeuver(text);
        }

        String roundaboutSource = instruction + " " + primaryLine + " " + bigText;
        int roundaboutExit = (maneuver == NavInstruction.Maneuver.ROUNDABOUT)
                ? extractRoundaboutExit(roundaboutSource)
                : 0;

        String eta = !TextUtils.isEmpty(subText) && !subText.equals(instruction)
                ? subText
                : (!TextUtils.isEmpty(secondaryLine) && !secondaryLine.equals(instruction) ? secondaryLine : "");

        return new NavInstruction(
                true,
                maneuver,
                roundaboutExit,
                distance,
                instruction,
                eta
        );
    }

    public static NavInstruction.Maneuver detectManeuver(String rawText) {
        if (TextUtils.isEmpty(rawText)) {
            return NavInstruction.Maneuver.UNKNOWN;
        }
        String s = rawText.toLowerCase(Locale.ROOT);

        // 1. Roundabout / Rotary
        if (containsAny(s, "roundabout", "rotary", "traffic circle", "rotonda", "rotatoria", "rond-point", "glorieta", "kreisverkehr")) {
            return NavInstruction.Maneuver.ROUNDABOUT;
        }

        // 2. U-turn
        if (containsAny(s, "u-turn", "u turn", "make a u", "inversione", "demi-tour", "cambio de sentido", "wenden")) {
            return NavInstruction.Maneuver.U_TURN;
        }

        // 3. Sharp / Slight / Standard Left
        if (containsAny(s, "sharp left", "svolta a sinistra stretta", "stretta a sinistra")) {
            return NavInstruction.Maneuver.SHARP_LEFT;
        }
        if (containsAny(s, "slight left", "bear left", "keep left", "tieni la sinistra", "leggermente a sinistra")) {
            return NavInstruction.Maneuver.SLIGHT_LEFT;
        }
        if (containsAny(s, "turn left", "left onto", "left toward", "svolta a sinistra", "a sinistra", "sinistra", "gauche", "izquierda", "links")) {
            return NavInstruction.Maneuver.TURN_LEFT;
        }

        // 4. Sharp / Slight / Standard Right
        if (containsAny(s, "sharp right", "svolta a destra stretta", "stretta a destra")) {
            return NavInstruction.Maneuver.SHARP_RIGHT;
        }
        if (containsAny(s, "slight right", "bear right", "keep right", "tieni la destra", "leggermente a destra")) {
            return NavInstruction.Maneuver.SLIGHT_RIGHT;
        }
        if (containsAny(s, "turn right", "right onto", "right toward", "svolta a destra", "a destra", "destra", "droite", "derecha", "rechts")) {
            return NavInstruction.Maneuver.TURN_RIGHT;
        }

        // 5. Exit / Merge
        if (containsAny(s, "take exit", "take the exit", "exit ", "prendi l'uscita", "uscita ", "ausfahrt")) {
            return NavInstruction.Maneuver.EXIT;
        }
        if (containsAny(s, "merge", "immettiti", "entra in")) {
            return NavInstruction.Maneuver.MERGE;
        }

        // 6. Straight / Continue / Head
        if (containsAny(s, "continue", "go straight", "straight", "head ", "proceed", "prosegui", "dritto", "continua", "procedi", "dirigiti", "tout droit", "geradeaus", "recto")) {
            return NavInstruction.Maneuver.STRAIGHT;
        }

        // 7. Arrived (strict phrases only — never match bare "arrivo" from ETA strings)
        if (containsAny(s, "you have arrived", "arrived at", "sei arrivato", "a destinazione", "destination is on", "la tua destinazione")) {
            return NavInstruction.Maneuver.ARRIVED;
        }

        return NavInstruction.Maneuver.UNKNOWN;
    }

    private static int extractRoundaboutExit(String text) {
        if (TextUtils.isEmpty(text)) return 0;
        Matcher m = ROUNDABOUT_EXIT_PATTERN.matcher(text);
        if (m.find()) {
            String num = m.group(1) != null ? m.group(1) : m.group(2);
            if (num != null) {
                try {
                    return Integer.parseInt(num);
                } catch (NumberFormatException ignored) {
                }
            }
        }
        return 0;
    }

    private static boolean containsAny(String haystack, String... needles) {
        for (String n : needles) {
            if (haystack.contains(n)) return true;
        }
        return false;
    }

    private static String charSeqToString(CharSequence cs) {
        return cs != null ? cs.toString().trim() : "";
    }

    private static String normalizeSpaces(String s) {
        return s == null ? "" : s.trim().replaceAll("\\s+", " ");
    }
}
