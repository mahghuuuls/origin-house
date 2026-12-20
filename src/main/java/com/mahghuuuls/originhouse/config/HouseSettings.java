package com.mahghuuuls.originhouse.config;

import java.io.File;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.function.Predicate;
import java.util.regex.Pattern;

import net.minecraft.util.ResourceLocation;
import net.minecraftforge.common.config.Configuration;

public final class HouseSettings {
    private static final Pattern ID = Pattern.compile("[a-z0-9_-][a-z0-9_.-]*:[a-z0-9_-][a-z0-9_.-]*(/[a-z0-9_-][a-z0-9_.-]*)*");
    private static final String DEFAULT_RADIUS = "10000";
    private static final String DEFAULT_LIMIT = "8";
    public final ResourceLocation template;
    public final String error;
    public final int radius;
    public final int limit;
    public final boolean diagnostics;
    public final Set<ResourceLocation> whitelist;
    public final Set<ResourceLocation> blacklist;

    private HouseSettings(ResourceLocation template, String error, int radius, int limit, boolean diagnostics,
                          Set<ResourceLocation> whitelist, Set<ResourceLocation> blacklist) {
        this.template = template;
        this.error = error;
        this.radius = radius;
        this.limit = limit;
        this.diagnostics = diagnostics;
        this.whitelist = Collections.unmodifiableSet(whitelist);
        this.blacklist = Collections.unmodifiableSet(blacklist);
    }

    public static HouseSettings load(File file) {
        Configuration config = new Configuration(file);
        config.load();
        String value = config.getString("template", "general", "",
                "Pack template ID, for example example:starter. Leave empty to keep vanilla spawn. Restart after editing.");
        String radius = config.getString("searchRadius", "general", DEFAULT_RADIUS,
                "Maximum horizontal spawn marker distance in blocks (1-10000).");
        String limit = config.getString("siteLimit", "general", DEFAULT_LIMIT,
                "Maximum terrain sites (1-32). Rotations share a site.");
        String[] allowed = biomeList(config, "biomeWhitelist",
                "One biome ID per line, e.g. minecraft:plains. Empty allows all.");
        String[] denied = biomeList(config, "biomeBlacklist",
                "Excluded biome IDs. Overrides the whitelist.");
        boolean detail = config.getBoolean("diagnostics", "general", false, "Log a bounded search summary.");
        if (config.hasChanged()) {
            config.save();
        }
        return parse(value.trim(), radius, limit, allowed, denied, detail);
    }

    private static String[] biomeList(Configuration config, String key, String comment) {
        // Reading a scalar as a Forge list can silently discard the only restriction.
        if (config.hasKey("general", key) && !config.getCategory("general").get(key).isList()) {
            return new String[] {config.getCategory("general").get(key).getString()};
        }
        return config.getStringList(key, "general", new String[0], comment);
    }

    static HouseSettings parse(String value) {
        return parse(value, DEFAULT_RADIUS, DEFAULT_LIMIT, new String[0], new String[0], false);
    }

    static HouseSettings parse(String value, String radius, String limit, String[] allowed, String[] denied,
                               boolean detail) {
        String error = null;
        if (!value.isEmpty()) {
            try {
                ResourceLocation template = identifier("template", value);
                return new HouseSettings(template, null, number("searchRadius", radius, 10000),
                        number("siteLimit", limit, 32), detail, ids("biomeWhitelist", allowed),
                        ids("biomeBlacklist", denied));
            } catch (IllegalArgumentException invalid) {
                error = invalid.getMessage();
            }
        }
        return new HouseSettings(null, error, 0, 0, detail, Collections.emptySet(), Collections.emptySet());
    }

    private static int number(String key, String value, int max) {
        try {
            int n = Integer.parseInt(value.trim());
            if (n >= 1 && n <= max) {
                return n;
            }
        } catch (NumberFormatException invalid) {
            // Use the same range message for malformed values and overflow.
        }
        throw new IllegalArgumentException("Invalid " + key + " '" + value + "'. Use a whole number from 1 to " + max);
    }

    private static ResourceLocation identifier(String key, String value) {
        if (!ID.matcher(value).matches()) {
            throw new IllegalArgumentException("Invalid " + key + " '" + value + "'. Use namespace:path.");
        }
        return new ResourceLocation(value);
    }

    private static Set<ResourceLocation> ids(String key, String[] values) {
        Set<ResourceLocation> ids = new LinkedHashSet<>();
        for (String value : values) {
            ids.add(identifier(key, value.trim()));
        }
        return ids;
    }

    public String validateBiomes(Predicate<ResourceLocation> registered) {
        for (ResourceLocation id : whitelist) {
            if (!registered.test(id)) {
                return "Unknown biomeWhitelist entry " + id + ". Use a registered biome ID.";
            }
        }
        for (ResourceLocation id : blacklist) {
            if (!registered.test(id)) {
                return "Unknown biomeBlacklist entry " + id + ". Use a registered biome ID.";
            }
        }
        if (!whitelist.isEmpty() && blacklist.containsAll(whitelist)) {
            return "No eligible biome. biomeBlacklist excludes the entire biomeWhitelist.";
        }
        return null;
    }

    public boolean allows(ResourceLocation id) {
        return id != null && !blacklist.contains(id) && (whitelist.isEmpty() || whitelist.contains(id));
    }
}