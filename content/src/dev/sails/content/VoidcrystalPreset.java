package dev.sails.content;

import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;

/**
 * Voidcrystal vein presets shared by {@code sails:voidcrystal_ore} (p0..p5) and
 * {@code sails:voidcrystal_cluster} (p0..p4, p5 is a plain cap without a cluster).
 * Weights follow docs/drops/drop-1-echoes/art/v0.5/split/geometry.json.
 */
public enum VoidcrystalPreset implements StringRepresentable {
    P0("p0", 30),
    P1("p1", 25),
    P2("p2", 25),
    P3("p3", 12),
    P4("p4", 15),
    P5("p5", 18);

    private static final VoidcrystalPreset[] VALUES = values();
    private static final int TOTAL_WEIGHT;

    static {
        int total = 0;
        for (VoidcrystalPreset preset : VALUES) {
            total += preset.weight;
        }
        TOTAL_WEIGHT = total;
    }

    private final String name;
    private final int weight;

    VoidcrystalPreset(String name, int weight) {
        this.name = name;
        this.weight = weight;
    }

    @Override
    public String getSerializedName() {
        return this.name;
    }

    public int weight() {
        return this.weight;
    }

    public boolean hasCluster() {
        return this != P5;
    }

    public static VoidcrystalPreset randomWeighted(RandomSource random) {
        int roll = random.nextInt(TOTAL_WEIGHT);
        for (VoidcrystalPreset preset : VALUES) {
            roll -= preset.weight;
            if (roll < 0) {
                return preset;
            }
        }
        return P0;
    }
}