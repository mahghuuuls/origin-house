package com.mahghuuuls.originhouse.config;

import net.minecraft.util.ResourceLocation;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class HouseSettingsTest {
    @Test
    void distinguishesNoSelectionFromInvalidPaths() {
        assertNull(HouseSettings.parse("").template);
        assertNull(HouseSettings.parse("").error);
        assertNotNull(HouseSettings.parse("pack:../escape").error);
        assertNotNull(HouseSettings.parse("starter").error);
        assertEquals("pack:houses/start", HouseSettings.parse("pack:houses/start").template.toString());
    }

    @Test
    void validatesDefaultsAndLimits() {
        HouseSettings defaults = HouseSettings.parse("pack:home");
        assertEquals(10000, defaults.radius);
        assertEquals(8, defaults.limit);
        assertFalse(defaults.diagnostics);
        assertTrue(defaults.allows(new ResourceLocation("mod:land")));
        String[] empty = {};
        assertEquals(512, HouseSettings.parse("pack:home", "512", "8", empty, empty, false).radius);
        for (String invalid : new String[] {"0", "-1", "1.2", "bad", "2147483648", ""}) {
            assertNotNull(HouseSettings.parse("pack:home", invalid, "1", empty, empty, false).error);
            assertNotNull(HouseSettings.parse("pack:home", "1", invalid, empty, empty, false).error);
        }
        assertEquals(1, HouseSettings.parse("pack:home", "1", "1", empty, empty, false).radius);
        assertEquals(2048, HouseSettings.parse("pack:home", "2048", "32", empty, empty, false).radius);
        for (int valid : new int[] {2049, 10000}) {
            assertEquals(valid, HouseSettings.parse("pack:home", String.valueOf(valid), "1", empty, empty, false).radius);
        }
        for (String invalid : new String[] {"0", "1.5", "10001"}) {
            String error = HouseSettings.parse("pack:home", invalid, "1", empty, empty, false).error;
            assertTrue(error.contains(invalid));
            assertTrue(error.contains("1 to 10000"));
        }
        assertNotNull(HouseSettings.parse("pack:home", "1", "33", empty, empty, false).error);
    }

    @Test
    void validatesNamesAndAppliesBlacklistFirst() {
        String[] both = {"mod:land", "mod:coast"};
        String[] one = {"mod:land"};
        HouseSettings settings = HouseSettings.parse("pack:home", "1", "1", both, one, true);
        assertTrue(settings.diagnostics);
        assertNull(settings.validateBiomes(id -> true));
        assertTrue(settings.validateBiomes(id -> false).contains("Unknown"));
        assertTrue(settings.allows(new ResourceLocation("mod:coast")));
        assertFalse(settings.allows(new ResourceLocation("mod:land")));
        assertFalse(settings.allows(new ResourceLocation("other:land")));
        assertTrue(HouseSettings.parse("pack:home", "1", "1", one, both, false)
                .validateBiomes(id -> true).contains("excludes"));
        assertNotNull(HouseSettings.parse("pack:home", "1", "1", both, new String[] {"oops"}, false).error);
    }
}
