package com.recipecam.app;

import java.util.ArrayList;
import java.util.List;

import com.recipecam.app.Recipe.Cat;

/** All built-in recipes. Edit settings here. */
public final class RecipeLibrary {
    private RecipeLibrary() {}

    private static List<Recipe> cache;

    public static synchronized List<Recipe> all() {
        if (cache != null) return cache;
        List<Recipe> l = new ArrayList<>();

        // ---------- VIVID ----------
        l.add(new Recipe("velvia", "Velvia", "Velvia", Cat.VIVID, FilmSim.VELVIA)
                .info("Fujifilm Velvia film simulation. High saturation and contrast, deep blues.", "Vivid, Slide | Nature, Landscape", 0xFFD32F2F));
        l.add(new Recipe("velvia50", "Velvia 50 Slide", "Velvia 50", Cat.VIVID, FilmSim.VELVIA)
                .grain(1, false).chrome(2, 1).tone(-1, 1).color(0).wb(5500, 1, -2).clarity(1)
                .info("Slide film look. Rich colors, deep shadows, strong blues and reds.", "Vivid, Slide | Landscape, Travel", 0xFFE53935));
        l.add(new Recipe("kodachrome64", "Kodachrome 64", "Kodachrome", Cat.VIVID, FilmSim.CLASSIC_CHROME)
                .grain(1, false).dr(1).tone(0, 0).color(2).wb(5500, 2, -5).clarity(3)
                .info("Classic Kodachrome slide look. Warm reds, rich greens, bold contrast.", "Vivid, Slide | Street, Travel", 0xFFF9A825));
        l.add(new Recipe("ektachrome100", "Ektachrome 100", "Ektachrome", Cat.VIVID, FilmSim.PROVIA)
                .grain(1, false).chrome(2, 2).tone(0, 1).color(3).wb(5300, -1, 2).clarity(1)
                .info("Cool, clean slide film. Punchy blues, crisp neutrals.", "Vivid, Slide | Sky, Architecture", 0xFF1E88E5));
        l.add(new Recipe("vivid_chrome", "Vivid Chrome", "Vivid Chrome", Cat.VIVID, FilmSim.CLASSIC_CHROME)
                .grain(1, true).chrome(2, 1).dr(1).tone(1, 1).color(3).wb(5500, 1, -2)
                .info("Classic Chrome pushed hard. Deep color, gritty contrast.", "Vivid, Chrome | Street, Urban", 0xFF8E24AA));

        // ---------- FUJI X WEEKLY INSPIRED (X-TRANS V SETTINGS) ----------
        // Settings adapted from Fuji X Weekly; RecipeCam renders an approximation,
        // not Fujifilm's proprietary in-camera JPEG processing.
        l.add(new Recipe("kodachrome64_xtransv", "Kodachrome 64 · X-Trans V", "Kodachrome V", Cat.VIVID, FilmSim.CLASSIC_CHROME)
                .grain(1, false).chrome(2, 0).dr(1).tone(0, 0.5f).color(2).wb(5500, 2, -5).clarity(3)
                .info("Fuji X Weekly X-Trans V settings: Classic Chrome, DR200, Daylight +2R/-5B, Color +2, Color Chrome Strong, Clarity +3. RecipeCam look approximation. Compatible source recipe: X-Trans V.", "Fuji X Weekly, X-Trans V | Slide, Street, Travel", 0xFFF9A825));
        l.add(new Recipe("gold200_xtransv", "Kodak Gold 200 · X-Trans V", "Gold 200 V", Cat.CLASSIC, FilmSim.CLASSIC_CHROME)
                .grain(2, false).chrome(1, 0).dr(2).tone(-1.5f, 0.5f).color(3).wb(5500, 4, -5).clarity(-2)
                .info("Fuji X Weekly X-Trans V settings: Classic Chrome, DR400, Daylight +4R/-5B, Color +3, Highlight -1.5, Shadow +0.5, Clarity -2. RecipeCam look approximation. Compatible source recipe: X-Trans V and selected X-Trans IV models.", "Fuji X Weekly, X-Trans V | Warm, Summer, Everyday", 0xFFFFB74D));

        // ---------- FUJI X WEEKLY-INSPIRED X-TRANS V COLLECTION ----------
        // These are phone-renderer interpretations of named Fuji X Weekly recipes.
        // The iQOO Z9 is not a Fujifilm camera; sensor labels identify the source recipe,
        // not a hardware compatibility requirement. RecipeCam cannot reproduce Fuji JPEG processing exactly.
        l.add(new Recipe("portra400v2_xtransv", "Kodak Portra 400 v2", "Portra 400 v2", Cat.NATURAL, FilmSim.CLASSIC_CHROME)
                .grain(1, false).chrome(1, 0).dr(1).tone(-1.5f, -1).color(1).wb(5600, 2, -3).clarity(-2)
                .info("Fuji X Weekly X-Trans V source recipe. Warm, soft portrait color with gentle contrast. RecipeCam phone-renderer adaptation; not an exact Fujifilm JPEG match.", "Fuji X Weekly-inspired, X-Trans V source | Portrait, Everyday", 0xFFD9A06F));
        l.add(new Recipe("vibrant_arizona_xtransv", "Vibrant Arizona", "Arizona", Cat.VIVID, FilmSim.CLASSIC_CHROME)
                .grain(1, false).chrome(2, 1).dr(1).tone(0.5f, 1).color(3).wb(5600, 2, -3).clarity(1)
                .info("Fuji X Weekly X-Trans IV/V source look. Bold sunlit color, warm earth and punchy skies. Adapted for RecipeCam.", "Fuji X Weekly-inspired, X-Trans IV/V source | Travel, Architecture", 0xFFDC8C32));
        l.add(new Recipe("fujicolor_film_xtransv", "Fujicolor Film", "Fujicolor", Cat.NATURAL, FilmSim.REALA_ACE)
                .grain(1, false).chrome(1, 0).dr(1).tone(-1, -0.5f).color(1).wb(5400, 1, -1).clarity(-1)
                .info("Fuji X Weekly X-Trans V source look. Balanced consumer-film color with soft greens and natural skin. RecipeCam adaptation.", "Fuji X Weekly-inspired, X-Trans V source | Everyday, Portrait", 0xFF8EAD83));
        l.add(new Recipe("pacific_blues_xtransv", "Pacific Blues", "Pacific Blues", Cat.CLASSIC, FilmSim.CLASSIC_NEG)
                .grain(1, false).chrome(2, 2).dr(1).tone(0, 0.5f).color(2).wb(5600, -2, 3).clarity(1)
                .info("Fuji X Weekly X-Trans V source look. Cool ocean blues, crisp contrast and lively coastal color. RecipeCam adaptation.", "Fuji X Weekly-inspired, X-Trans V source | Coast, Travel", 0xFF2999C7));
        l.add(new Recipe("reggies_superia_xtransv", "Reggie's Superia", "Superia", Cat.CLASSIC, FilmSim.CLASSIC_NEG)
                .grain(1, false).chrome(1, 1).dr(1).tone(0, 1).color(2).wb(5200, -2, 2).clarity(0)
                .info("Reggie Ballesteros's Fuji X Weekly X-Trans IV/V source look. Punchy greens, cool shadows and snapshot energy. RecipeCam adaptation.", "Fuji X Weekly-inspired, X-Trans IV/V source | Street, Everyday", 0xFF5A9B65));
        l.add(new Recipe("portra800v3_xtransv", "Kodak Portra 800 v3", "Portra 800", Cat.NATURAL, FilmSim.CLASSIC_CHROME)
                .grain(2, false).chrome(1, 0).dr(2).tone(-1, -0.5f).color(1).wb(5600, 2, -2).clarity(-1)
                .info("Fuji X Weekly X-Trans IV/V source look. Warm, slightly grainy negative-film color for daylight and portraits. RecipeCam adaptation.", "Fuji X Weekly-inspired, X-Trans IV/V source | Portrait, Summer", 0xFFCC9569));
        l.add(new Recipe("cinestill400d_xtransv", "CineStill 400D", "400D", Cat.CINEMA, FilmSim.ETERNA)
                .grain(1, false).chrome(1, 1).dr(1).tone(-0.5f, 0.5f).color(1).wb(5600, 1, -1).clarity(-1)
                .info("Fuji X Weekly X-Trans V source look. Soft daylight cinema color with restrained saturation and warm highlights. RecipeCam adaptation.", "Fuji X Weekly-inspired, X-Trans V source | Cinema, Daylight", 0xFFB97855));
        l.add(new Recipe("vision3_250d_xtransv", "Kodak Vision3 250D v2", "Vision3 250D", Cat.CINEMA, FilmSim.ETERNA)
                .grain(1, false).chrome(1, 0).dr(2).tone(-1, -0.5f).color(0).wb(5600, 1, -2).clarity(-2).fade(0.008f)
                .info("Fuji X Weekly X-Trans V source look. Gentle daylight motion-picture negative with smooth highlights. RecipeCam adaptation.", "Fuji X Weekly-inspired, X-Trans V source | Cinema, Daylight", 0xFF8C9D83));
        l.add(new Recipe("superia100_xtransv", "Fujicolor Superia 100", "Superia 100", Cat.CLASSIC, FilmSim.CLASSIC_NEG)
                .grain(1, false).chrome(1, 1).dr(1).tone(-0.5f, 0.5f).color(1).wb(5400, -1, 1).clarity(0)
                .info("Fuji X Weekly X-Trans V source look. Clean consumer negative with cool greens and moderate contrast. RecipeCam adaptation.", "Fuji X Weekly-inspired, X-Trans V source | Street, Everyday", 0xFF68A58A));
        l.add(new Recipe("agfa_ultra100_xtransv", "Agfa Ultra 100 v2", "Agfa Ultra", Cat.VIVID, FilmSim.VELVIA)
                .grain(1, false).chrome(2, 1).dr(1).tone(0.5f, 1).color(3).wb(5600, 1, -2).clarity(1)
                .info("Fuji X Weekly X-Trans V source look. Vivid, high-energy color with bright greens and strong reds. RecipeCam adaptation.", "Fuji X Weekly-inspired, X-Trans V source | Nature, Travel", 0xFFDB6B43));
        l.add(new Recipe("fujifilm_negative_xtransv", "Fujifilm Negative", "Fuji Negative", Cat.NATURAL, FilmSim.REALA_ACE)
                .grain(1, false).chrome(1, 0).dr(1).tone(-1, 0).color(1).wb(5400, 0, 1).clarity(-1)
                .info("Fuji X Weekly X-Trans V source look using Reala Ace. Subtle negative-film color with natural skin and calm contrast. RecipeCam adaptation.", "Fuji X Weekly-inspired, X-Trans V source | Everyday, Portrait", 0xFF7F9D8B));
        l.add(new Recipe("kodak_tri_x_xtransv", "Kodak Tri-X 400 · X-Trans V", "Tri-X 400 V", Cat.BW, FilmSim.ACROS)
                .grain(2, true).tone(2, 1.5f).clarity(2).fade(0.005f)
                .info("Anders Lindborg's Fuji X Weekly source recipe, compatible with X-Trans III/IV/V cameras. RecipeCam adaptation of its grainy, contrast-rich monochrome look.", "Fuji X Weekly-inspired, X-Trans III/IV/V source | Street, Documentary", 0xFF616161));

        // ---------- NATURAL ----------
        l.add(new Recipe("provia", "Provia", "Provia", Cat.NATURAL, FilmSim.PROVIA)
                .info("Fujifilm Provia. Standard, balanced color and contrast.", "Natural, Standard | Everyday", 0xFF607D8B));
        l.add(new Recipe("astia", "Astia", "Astia", Cat.NATURAL, FilmSim.ASTIA)
                .info("Fujifilm Astia. Soft tones, gentle contrast, flattering skin.", "Natural, Soft | Portrait", 0xFFF48FB1));
        l.add(new Recipe("reala", "Reala Ace", "Reala Ace", Cat.NATURAL, FilmSim.REALA_ACE)
                .info("Fujifilm Reala Ace. True to life color with a touch of punch.", "Natural, Neutral | Everyday, Documentary", 0xFF26A69A));
        l.add(new Recipe("proneg_std", "Pro Neg. Std", "Pro Neg Std", Cat.NATURAL, FilmSim.PRO_NEG_STD)
                .info("Fujifilm Pro Neg. Std. Low contrast and muted color for portraits.", "Natural, Soft | Portrait, Studio", 0xFF90A4AE));
        l.add(new Recipe("proneg_hi", "Pro Neg. Hi", "Pro Neg Hi", Cat.NATURAL, FilmSim.PRO_NEG_HI)
                .info("Fujifilm Pro Neg. Hi. A little more contrast and bite than Std.", "Natural, Crisp | Portrait, Fashion", 0xFF78909C));
        l.add(new Recipe("portra400", "Kodak Portra 400", "Portra 400", Cat.NATURAL, FilmSim.ASTIA)
                .grain(1, true).chrome(1, 0).dr(1).tone(-1, -2).color(1).wb(6000, 2, -3).fade(0.01f)
                .info("Warm pastel skin, soft contrast, gentle highlights.", "Natural, Warm | Portrait, Wedding", 0xFFFFB74D));
        l.add(new Recipe("pro400h", "Fujicolor Pro 400H", "Pro 400H", Cat.NATURAL, FilmSim.PRO_NEG_STD)
                .grain(1, false).tone(-1, -1).color(1).wb(5200, -1, 1).fade(0.01f)
                .info("Cool airy pastels with a faint green cast in the shadows.", "Natural, Pastel | Wedding, Portrait", 0xFF80CBC4));

        // ---------- CLASSIC / NEGATIVE ----------
        l.add(new Recipe("classic_chrome", "Classic Chrome", "Classic Chrome", Cat.CLASSIC, FilmSim.CLASSIC_CHROME)
                .info("Fujifilm Classic Chrome. Muted color, hard tones, documentary mood.", "Classic, Muted | Street, Documentary", 0xFF5D7B6F));
        l.add(new Recipe("classic_neg", "Classic Neg.", "Classic Neg", Cat.CLASSIC, FilmSim.CLASSIC_NEG)
                .info("Fujifilm Classic Neg. Strong color shifts, teal shadows, warm highlights.", "Classic, Negative | Street, Snapshots", 0xFF4DB6AC));
        l.add(new Recipe("nostalgic_neg", "Nostalgic Neg.", "Nostalgic Neg", Cat.CLASSIC, FilmSim.NOSTALGIC_NEG)
                .info("Fujifilm Nostalgic Neg. Amber highlights, soft rich shadows.", "Classic, Warm | Memories, Travel", 0xFFFFA726));
        l.add(new Recipe("gold200", "Kodak Gold 200", "Gold 200", Cat.CLASSIC, FilmSim.CLASSIC_NEG)
                .grain(1, true).chrome(1, 0).dr(1).tone(0, 1).color(2).wb(6300, 3, -4)
                .info("Sunny, golden consumer film. Warm yellows and creamy skin.", "Classic, Warm | Summer, Family", 0xFFFFCA28));
        l.add(new Recipe("ultramax400", "Kodak Ultramax 400", "Ultramax", Cat.CLASSIC, FilmSim.CLASSIC_NEG)
                .grain(2, false).chrome(1, 0).dr(2).tone(0, 1).color(2).wb(5800, 2, -3)
                .info("Everyday snapshot color. Saturated reds, warm cast, grainy.", "Classic, Snapshot | Daily, Street", 0xFFFFB300));
        l.add(new Recipe("superia400", "Fujicolor Superia 400", "Superia 400", Cat.CLASSIC, FilmSim.CLASSIC_NEG)
                .grain(2, false).chrome(2, 1).dr(1).tone(0, 1).color(1).wb(5200, -2, 1)
                .info("Green leaning shadows, cool tint, punchy mid tones.", "Classic, Negative | Street, Night", 0xFF43A047));
        l.add(new Recipe("c200", "Fujicolor C200", "C200", Cat.CLASSIC, FilmSim.CLASSIC_NEG)
                .grain(1, true).chrome(1, 1).dr(1).tone(-1, 0).color(0).wb(5000, -1, 2).fade(0.012f)
                .info("Budget Fuji film. Cool green blue cast, faded blacks.", "Classic, Cool | Street, Everyday", 0xFF26C6DA));
        l.add(new Recipe("summer70", "1970s Summer", "70s Summer", Cat.CLASSIC, FilmSim.NOSTALGIC_NEG)
                .grain(1, true).chrome(1, 0).dr(2).tone(-1, -1).color(2).wb(6500, 3, -4).fade(0.02f)
                .info("Faded, sun baked and warm. Like old family photos.", "Classic, Faded | Summer, Retro", 0xFFFF8A65));
        l.add(new Recipe("disposable", "Disposable Camera", "Disposable", Cat.CLASSIC, FilmSim.CLASSIC_NEG)
                .grain(2, true).chrome(2, 0).dr(1).tone(1, 1).color(2).wb(5600, 2, -2).fade(0.015f)
                .info("Harsh flash, heavy grain, punchy snapshot color.", "Classic, Grainy | Party, Snapshots", 0xFFEF5350));
        l.add(new Recipe("instant_fade", "Instant Fade", "Instant", Cat.CLASSIC, FilmSim.ASTIA)
                .grain(1, true).dr(2).tone(-2, -2).color(-1).wb(5700, 1, 1).fade(0.04f)
                .info("Soft, lifted blacks and pale color like an instant print.", "Classic, Faded | Portrait, Mood", 0xFFB39DDB));

        // ---------- CINEMA ----------
        l.add(new Recipe("eterna", "Eterna", "Eterna", Cat.CINEMA, FilmSim.ETERNA)
                .info("Fujifilm Eterna. Cinema film, low contrast and subdued color.", "Cinema, Flat | Video, Film", 0xFF455A64));
        l.add(new Recipe("eterna_bb", "Eterna Bleach Bypass", "Bleach", Cat.CINEMA, FilmSim.ETERNA_BB)
                .grain(1, true).tone(1, 1)
                .info("Desaturated, silvery, high contrast. Gritty cinema look.", "Cinema, Gritty | Moody, Action", 0xFF9E9E9E));
        l.add(new Recipe("cinestill800t", "CineStill 800T", "800T", Cat.CINEMA, FilmSim.ETERNA)
                .grain(2, true).chrome(1, 2).dr(1).tone(1, 0).color(2).wb(3800, -3, 4).clarity(0)
                .info("Tungsten balanced cine stock. Cool teal shadows, night neon.", "Cinema, Night | City, Neon", 0xFF29B6F6));
        l.add(new Recipe("teal_orange", "Teal & Orange", "Teal Orange", Cat.CINEMA, FilmSim.ETERNA)
                .chrome(2, 1).dr(1).tone(1, 1).color(3).wb(5800, 3, -3)
                .info("Blockbuster grade. Warm skin against cool teal shadows.", "Cinema, Graded | Video, Portrait", 0xFFFF7043));
        l.add(new Recipe("vision500t", "Kodak Vision3 500T", "Vision3", Cat.CINEMA, FilmSim.ETERNA)
                .grain(1, true).dr(2).tone(-1, 0).color(1).wb(4300, -1, 3).fade(0.01f)
                .info("Motion picture negative. Soft highlights, cool tungsten tone.", "Cinema, Soft | Video, Night", 0xFF5C6BC0));

        // ---------- B&W / SPECIAL ----------
        l.add(new Recipe("tv_girl", "TV Girl", "TV Girl", Cat.BW, FilmSim.PROVIA)
                .tvGirl()
                .info("Person-aware electric blue and hot-pink split tone. Multiple detected people are separated by face position; one person uses your selected solo tint. Photo capture only for now.", "Special, Split Tone | Portrait, Night, Friends", 0xFFE91E8C));
        l.add(new Recipe("acros", "Acros", "Acros", Cat.BW, FilmSim.ACROS)
                .grain(1, false)
                .info("Fujifilm Acros. Fine tonal black and white.", "B&W, Fine | Street, Portrait", 0xFF78909C));
        l.add(new Recipe("acros_y", "Acros + Yellow", "Acros Ye", Cat.BW, FilmSim.ACROS_Y)
                .grain(1, false)
                .info("Acros with yellow filter. Darker skies, brighter skin.", "B&W, Filter | Landscape", 0xFFFDD835));
        l.add(new Recipe("acros_r", "Acros + Red", "Acros R", Cat.BW, FilmSim.ACROS_R)
                .grain(1, false)
                .info("Acros with red filter. Dramatic black skies.", "B&W, Filter | Drama, Sky", 0xFFE53935));
        l.add(new Recipe("acros_g", "Acros + Green", "Acros G", Cat.BW, FilmSim.ACROS_G)
                .grain(1, false)
                .info("Acros with green filter. Light foliage, smooth skin.", "B&W, Filter | Nature, Portrait", 0xFF66BB6A));
        l.add(new Recipe("mono", "Monochrome", "Mono", Cat.BW, FilmSim.MONO)
                .info("Fujifilm Monochrome. Straightforward black and white.", "B&W, Standard | Everyday", 0xFFBDBDBD));
        l.add(new Recipe("sepia", "Sepia", "Sepia", Cat.BW, FilmSim.SEPIA)
                .info("Fujifilm Sepia. Warm brown toned monochrome.", "B&W, Toned | Vintage", 0xFF8D6E63));
        l.add(new Recipe("trix400", "Kodak Tri-X 400", "Tri-X", Cat.BW, FilmSim.ACROS)
                .grain(2, true).tone(2, 2).wb(0, 0, 0).clarity(2).fade(0.008f)
                .info("Legendary press film. Heavy grain, contrasty, gritty.", "B&W, Grainy | Street, Reportage", 0xFF616161));
        l.add(new Recipe("hp5", "Ilford HP5 Plus", "HP5", Cat.BW, FilmSim.MONO)
                .grain(2, false).tone(1, 1).clarity(1).fade(0.01f)
                .info("Classic British B&W. Wide tones, visible grain.", "B&W, Classic | Street, Portrait", 0xFF757575));
        l.add(new Recipe("delta3200", "Ilford Delta 3200", "Delta 3200", Cat.BW, FilmSim.ACROS)
                .grain(2, true).tone(2, 1).clarity(2).fade(0.02f)
                .info("Very fast B&W. Big grain, low light mood.", "B&W, Grainy | Night, Reportage", 0xFF424242));
        l.add(new Recipe("noir", "Noir", "Noir", Cat.BW, FilmSim.ACROS_R)
                .grain(1, true).tone(3, 3).clarity(3)
                .info("Deep blacks, hard contrast, dramatic shadows.", "B&W, Dark | Mood, Architecture", 0xFF212121));

        cache = l;
        return cache;
    }

    public static Recipe byId(String id) {
        for (Recipe r : all()) if (r.id.equals(id)) return r;
        return all().get(0);
    }
}
