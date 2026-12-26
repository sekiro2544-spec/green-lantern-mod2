package com.fanmod.powerring;

import java.util.Locale;

/**
 * Девять Корпусов спектра эмоций. Названия, цвета и особенности придуманы для мода.
 * plate это цвет брони, glow это цвет свечения. costMul меняет расход энергии, damageMul урон.
 */
public enum Corps {
    WILL("will", 0x30F070, 0x182C20, 0.85F, 1.0F),
    FEAR("fear", 0xFFD926, 0x3A3210, 1.0F, 1.15F),
    RAGE("rage", 0xFF3A22, 0x3A1410, 1.25F, 1.35F),
    GREED("greed", 0xFF8C1A, 0x3A2410, 0.9F, 1.0F),
    HOPE("hope", 0x3C82FF, 0x14264A, 0.75F, 0.8F),
    COMPASSION("compassion", 0x7A5CFF, 0x221A4A, 1.0F, 1.0F),
    LOVE("love", 0xF058FF, 0x3E1844, 1.0F, 0.9F),
    DEATH("death", 0xB4C0C8, 0x1E1F24, 1.0F, 1.3F),
    LIFE("life", 0xF4F8FF, 0xA0A6B0, 1.0F, 1.0F);

    /** Серый уровень базовой текстуры костюма. */
    public static final float GRAY = 170.0F;

    public final String id;
    public final int glow;
    public final int plate;
    public final float costMul;
    public final float damageMul;
    public final float[] mult = new float[3];

    Corps(String id, int glow, int plate, float costMul, float damageMul) {
        this.id = id;
        this.glow = glow;
        this.plate = plate;
        this.costMul = costMul;
        this.damageMul = damageMul;
        mult[0] = Math.min(1.0F, (plate >> 16 & 255) / GRAY);
        mult[1] = Math.min(1.0F, (plate >> 8 & 255) / GRAY);
        mult[2] = Math.min(1.0F, (plate & 255) / GRAY);
    }

    public static Corps byIndex(int index) {
        Corps[] all = values();
        return all[Math.floorMod(index, all.length)];
    }

    public String key() {
        return "corps.powerring." + id;
    }

    public String loreKey() {
        return "corps.powerring." + id + ".lore";
    }

    public String id() {
        return id.toLowerCase(Locale.ROOT);
    }

    /** Перекрашивает зелёный цвет свечения в цвет Корпуса, сохраняя белую сердцевину. */
    public int recolor(int rgb) {
        if (this == WILL) return rgb;
        int r = rgb >> 16 & 255;
        int g = rgb >> 8 & 255;
        int b = rgb & 255;
        int max = Math.max(r, Math.max(g, b));
        if (max == 0) return rgb;
        int min = Math.min(r, Math.min(g, b));
        float white = (float) min / max;
        float k = max / 255.0F;
        int tr = glow >> 16 & 255;
        int tg = glow >> 8 & 255;
        int tb = glow & 255;
        int or = (int) ((tr * (1.0F - white) + 255 * white) * k);
        int og = (int) ((tg * (1.0F - white) + 255 * white) * k);
        int ob = (int) ((tb * (1.0F - white) + 255 * white) * k);
        return or << 16 | og << 8 | ob;
    }

    /** Цвет объёмной детали: яркость исходного цвета, окрашенная под броню Корпуса. */
    public int armor(int rgb) {
        float lum = 0.299F * (rgb >> 16 & 255) + 0.587F * (rgb >> 8 & 255) + 0.114F * (rgb & 255);
        float gray = Math.min(255.0F, lum * (GRAY / 40.0F));
        int r = (int) (gray * mult[0]);
        int g = (int) (gray * mult[1]);
        int b = (int) (gray * mult[2]);
        return r << 16 | g << 8 | b;
    }
}
