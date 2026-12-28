package com.neighborsbear.caughtoncamera;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class Settings {
    public static final ModConfigSpec SERVER, CLIENT;
    public static final ModConfigSpec.BooleanValue COORDINATES, FIELD_GUIDE;
    public static final ModConfigSpec.BooleanValue SCREEN_CAPTION, FRAME_CAPTION;

    static {
        var server = new ModConfigSpec.Builder();
        COORDINATES = server.comment("Store where the photographer stood. Shown only in the photo's tooltip.").define("coordinates", true);
        FIELD_GUIDE = server.comment("Photographing a mob or plant also adds it to the Field Guide, if that mod is installed.").define("field_guide", true);
        SERVER = server.build();
        var client = new ModConfigSpec.Builder();
        SCREEN_CAPTION = client.comment("Show the record next to a photo opened from the hand or an album.").define("screen_caption", true);
        FRAME_CAPTION = client.comment("Show the record when looking at a photo in an image frame.").define("frame_caption", true);
        CLIENT = client.build();
    }

    private Settings() {}
}
