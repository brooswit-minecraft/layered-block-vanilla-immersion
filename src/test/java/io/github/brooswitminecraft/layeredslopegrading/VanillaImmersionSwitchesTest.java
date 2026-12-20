package io.github.brooswitminecraft.layeredslopegrading;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * The four combinations of Layered Block Vanilla Immersion's two switches, plus the legacy
 * Dynamic Paths {@code erosionEnabled} master toggle that an existing config file may hold.
 * The switches are independent: neither feature's result depends on the other's switch.
 */
class VanillaImmersionSwitchesTest {
    @Test
    void allFourSwitchCombinationsAreIndependent() {
        boolean[] values = {true, false};
        for (boolean grading : values) {
            for (boolean dynamicPaths : values) {
                // Legacy erosionEnabled left on (its new default), so only the switches decide.
                assertEquals(grading, VanillaImmersionSwitches.gradingEffective(grading),
                        "grading=" + grading + " dynamicPaths=" + dynamicPaths);
                assertEquals(dynamicPaths, VanillaImmersionSwitches.dynamicPathsEffective(dynamicPaths, true),
                        "grading=" + grading + " dynamicPaths=" + dynamicPaths);
            }
        }
    }

    @Test
    void bothFeaturesAreOnWithEveryDefault() {
        // New switches default true; erosionEnabled defaults true for a file written by this jar.
        assertTrue(VanillaImmersionSwitches.gradingEffective(true));
        assertTrue(VanillaImmersionSwitches.dynamicPathsEffective(true, true));
    }

    @Test
    void anExistingErosionEnabledFalseKeepsDynamicPathsOffEvenWithTheNewSwitchOn() {
        // An old layeredslopedynamicpaths-server.toml saying erosionEnabled = false (explicitly, or
        // the standalone mod's written default) is preserved, not overridden by dynamicPaths = true.
        assertFalse(VanillaImmersionSwitches.dynamicPathsEffective(true, false));
    }

    @Test
    void theNewSwitchCanTurnDynamicPathsOffWithoutEditingTheOldFile() {
        assertFalse(VanillaImmersionSwitches.dynamicPathsEffective(false, true));
        assertFalse(VanillaImmersionSwitches.dynamicPathsEffective(false, false));
    }
}
