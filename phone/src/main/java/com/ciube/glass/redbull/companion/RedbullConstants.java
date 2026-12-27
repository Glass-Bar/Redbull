package com.ciube.glass.redbull.companion;

import java.util.UUID;

public final class RedbullConstants {
    private RedbullConstants() {}

    public static final UUID REDBULL_UUID = UUID.fromString("a1b2c3d4-5e6f-4a7b-8c9d-0e1f2a3b4c5d");
    public static final byte MAGIC_BYTE = 0x20;

    public static final byte TYPE_NAV_UPDATE = 0x01;
    public static final byte TYPE_CONTROL = 0x02;

    public static final String MAPS_PACKAGE = "com.google.android.apps.maps";
}
