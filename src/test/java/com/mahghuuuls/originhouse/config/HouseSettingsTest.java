package com.mahghuuuls.originhouse.config;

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
}
