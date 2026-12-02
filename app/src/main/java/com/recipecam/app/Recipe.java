package com.recipecam.app;

/** One film look. Fuji recipe settings + base film simulation. */
public final class Recipe {
    public enum Cat {
        VIVID("VIVID"), NATURAL("NATURAL"), CLASSIC("CLASSIC / NEGATIVE"),
        CINEMA("CINEMA"), BW("B&W / SPECIAL"), CUSTOM("CUSTOM");
        public final String label;
        Cat(String l) { label = l; }
    }

    public final String id, name, shortName;
    public final Cat cat;
    public final FilmSim base;
    public String desc = "", tags = "";
    public int accent = 0xFF888888;
    // Fuji recipe settings
    public int grain = 0;      // 0 off, 1 weak, 2 strong
    public boolean grainLarge = false;
    public int cce = 0;        // color chrome effect 0 off,1 weak,2 strong
    public int ccb = 0;        // color chrome fx blue
    public int dr = 0;         // 0=DR100 1=DR200 2=DR400
    public float hl = 0, sh = 0;   // highlight / shadow tone
    public float color = 0;        // color -4..+4
    public int wbK = 0;            // 0 = auto/neutral, else kelvin
    public int wbR = 0, wbB = 0;   // WB shift
    public float clarity = 0;
    public float fade = 0;         // extra black lift
    public Lut customLut = null;   // imported .cube
    public boolean tvGirl = false; // person-aware blue/pink split-tone effect

    public Recipe(String id, String name, String shortName, Cat cat, FilmSim base) {
        this.id = id; this.name = name; this.shortName = shortName; this.cat = cat; this.base = base;
    }
    public Recipe info(String d, String t, int accent) { desc = d; tags = t; this.accent = accent; return this; }
    public Recipe grain(int g, boolean large) { grain = g; grainLarge = large; return this; }
    public Recipe chrome(int c, int b) { cce = c; ccb = b; return this; }
    public Recipe dr(int d) { dr = d; return this; }
    public Recipe tone(float h, float s) { hl = h; sh = s; return this; }
    public Recipe color(float c) { color = c; return this; }
    public Recipe wb(int k, int r, int b) { wbK = k; wbR = r; wbB = b; return this; }
    public Recipe clarity(float c) { clarity = c; return this; }
    public Recipe fade(float f) { fade = f; return this; }
    public Recipe tvGirl() { tvGirl = true; return this; }

    public String filmLabel() {
        return customLut != null ? "Custom LUT" : "Fujifilm " + base.label;
    }
}
