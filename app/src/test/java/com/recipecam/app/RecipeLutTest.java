package com.recipecam.app;

import org.junit.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.Assert.*;

public class RecipeLutTest {
    @Test public void everyBuiltInRecipeBuildsAValidLut() {
        Set<String> ids = new HashSet<>();
        assertFalse("recipe library must not be empty", RecipeLibrary.all().isEmpty());

        for (Recipe recipe : RecipeLibrary.all()) {
            assertTrue("duplicate recipe id: " + recipe.id, ids.add(recipe.id));
            Lut lut = Lut.forRecipe(recipe);
            assertNotNull(recipe.id, lut);
            assertTrue(recipe.id, lut.n >= 2);
            assertEquals(recipe.id, lut.n * lut.n * lut.n * 3, lut.data.length);

            for (int i = 0; i < lut.data.length; i++) {
                float value = lut.data[i];
                assertTrue(recipe.id + " LUT value at " + i + " is not finite",
                        !Float.isNaN(value) && !Float.isInfinite(value));
                assertTrue(recipe.id + " LUT value below zero at " + i, value >= 0f);
                assertTrue(recipe.id + " LUT value above one at " + i, value <= 1f);
            }

            int[][][] cube = lut.toLinearCube();
            assertEquals(lut.n, cube.length);
            assertEquals(lut.n, cube[0].length);
            assertEquals(lut.n, cube[0][0].length);
            for (int b = 0; b < lut.n; b += Math.max(1, lut.n / 8)) {
                for (int g = 0; g < lut.n; g += Math.max(1, lut.n / 8)) {
                    for (int r = 0; r < lut.n; r += Math.max(1, lut.n / 8)) {
                        assertEquals("opaque LUT entry for " + recipe.id, 0xFF000000,
                                cube[r][g][b] & 0xFF000000);
                    }
                }
            }
        }
        assertTrue("TV Girl recipe must exist", ids.contains("tv_girl"));
    }

    @Test public void lutApplyPreservesAlphaAndPixelCount() {
        Lut identity = Lut.build(RecipeLibrary.byId("provia"), 17);
        int[] pixels = {0x00112233, 0x804080C0, 0xFFFFFFFF, 0xFF000000};
        identity.apply(pixels, 0, pixels.length);
        assertEquals(0x00000000, pixels[0] & 0xFF000000);
        assertEquals(0x80000000, pixels[1] & 0xFF000000);
        assertEquals(0xFF000000, pixels[2] & 0xFF000000);
        assertEquals(0xFF000000, pixels[3] & 0xFF000000);
    }
}
