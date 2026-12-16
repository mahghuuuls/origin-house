package com.mahghuuuls.originhouse.config;

import java.io.File;
import java.util.regex.Pattern;

import net.minecraft.util.ResourceLocation;
import net.minecraftforge.common.config.Configuration;

public final class HouseSettings {
    private static final Pattern ID = Pattern.compile("[a-z0-9_-][a-z0-9_.-]*:[a-z0-9_-][a-z0-9_.-]*(/[a-z0-9_-][a-z0-9_.-]*)*");
    public final ResourceLocation template;
    public final String error;

    private HouseSettings(ResourceLocation template, String error) {
        this.template = template;
        this.error = error;
    }

    public static HouseSettings load(File file) {
        Configuration config = new Configuration(file);
        config.load();
        String value = config.getString("template", "general", "",
                "Pack template ID, for example example:starter. Leave empty to keep vanilla spawn. Restart after editing.");
        if (config.hasChanged()) {
            config.save();
        }
        return parse(value.trim());
    }

    static HouseSettings parse(String value) {
        if (value.isEmpty()) {
            return new HouseSettings(null, null);
        }
        if (!ID.matcher(value).matches()) {
            return new HouseSettings(null, "Invalid template '" + value + "'. Use namespace:path without an extension.");
        }
        return new HouseSettings(new ResourceLocation(value), null);
    }
}
