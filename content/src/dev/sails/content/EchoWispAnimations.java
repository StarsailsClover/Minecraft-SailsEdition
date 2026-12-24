package dev.sails.content;

/**
 * Echo Wisp v0.6 animation keyframes extracted from
 * docs/drops/drop-1-echoes/art/v0.5/anim/echo_wisp_anim_v0.6.bbmodel.
 *
 * <p>Times are in ticks (20 tps). Values follow Blockbench space: rotation in degrees,
 * position in model pixels (y up), scale as multiplier. Linear interpolation only.</p>
 */
public final class EchoWispAnimations {
    public static final int IDLE = 0;
    public static final int FLY = 1;
    public static final int STARTLE = 2;

    public static final int BODY = 0;
    public static final int BELL = 1;
    public static final int SKIRT = 2;
    public static final int CORE = 3;
    public static final int CHIME = 4;
    public static final int TENDRILS = 5;

    public static final int ROTATION = 0;
    public static final int POSITION = 1;
    public static final int SCALE = 2;

    private static final int BONE_COUNT = 6;
    private static final int CHANNEL_COUNT = 3;

    /** Key times per clip in ticks: idle (48t loop), fly (24t loop), startle (14t once). */
    private static final float[][] TIMES = {
        { 0.0F, 12.0F, 24.0F, 36.0F, 48.0F }, /* idle: 2.4s */
        { 0.0F, 6.0F, 12.0F, 18.0F, 24.0F }, /* fly: 1.2s */
        { 0.0F, 2.0F, 4.8F, 8.4F, 14.0F }, /* startle: 0.7s */
    };

    /** TRACKS[clip][bone][channel] -> flat x,y,z triplets for each key time (null = neutral). */
    private static final float[][][][] TRACKS = {
        { // IDLE
            { { 0.0F, 0.0F, 0.0F, 0.8F, 0.0F, 1.2F, 0.0F, 0.0F, 0.0F, -0.8F, 0.0F, -1.2F, 0.0F, 0.0F, 0.0F }, { 0.0F, 0.0F, 0.0F, 0.0F, 0.32F, 0.0F, 0.0F, 0.05F, 0.0F, 0.0F, -0.22F, 0.0F, 0.0F, 0.0F, 0.0F }, null }, // body
            { { 0.0F, 0.0F, 0.0F, -1.8F, 0.0F, -1.0F, 0.0F, 0.0F, 0.0F, 1.8F, 0.0F, 1.0F, 0.0F, 0.0F, 0.0F }, null, { 1.0F, 1.0F, 1.0F, 1.025F, 1.025F, 1.025F, 1.0F, 1.0F, 1.0F, 1.025F, 1.025F, 1.025F, 1.0F, 1.0F, 1.0F } }, // bell
            { { 0.0F, 0.0F, 0.0F, 3.5F, 0.0F, 2.5F, 0.0F, 0.0F, 0.0F, -3.5F, 0.0F, -2.5F, 0.0F, 0.0F, 0.0F }, null, { 1.0F, 1.0F, 1.0F, 0.97F, 1.03F, 0.97F, 1.06F, 0.96F, 1.06F, 0.97F, 1.03F, 0.97F, 1.0F, 1.0F, 1.0F } }, // skirt
            { null, null, { 0.94F, 0.94F, 0.94F, 1.08F, 1.08F, 1.08F, 0.96F, 0.96F, 0.96F, 1.06F, 1.06F, 1.06F, 0.94F, 0.94F, 0.94F } }, // core
            { { 0.0F, 0.0F, 0.0F, 5.0F, 0.0F, 3.0F, 0.0F, 0.0F, 0.0F, -5.0F, 0.0F, -3.0F, 0.0F, 0.0F, 0.0F }, null, null }, // chime
            { { 3.0F, 0.0F, 0.0F, -2.0F, 0.0F, 3.0F, -4.0F, 0.0F, 0.0F, 2.0F, 0.0F, -3.0F, 3.0F, 0.0F, 0.0F }, null, null }, // tendrils
        },
        { // FLY
            { { 7.0F, 0.0F, 0.0F, 10.0F, 0.0F, 2.5F, 7.0F, 0.0F, 0.0F, 10.0F, 0.0F, -2.5F, 7.0F, 0.0F, 0.0F }, { 0.0F, 0.1F, 0.0F, 0.0F, 0.38F, 0.0F, 0.0F, 0.05F, 0.0F, 0.0F, 0.32F, 0.0F, 0.0F, 0.1F, 0.0F }, null }, // body
            { { 0.0F, 0.0F, 0.0F, -2.0F, 0.0F, -1.2F, 0.0F, 0.0F, 0.0F, -2.0F, 0.0F, 1.2F, 0.0F, 0.0F, 0.0F }, null, { 1.0F, 1.0F, 1.0F, 1.05F, 0.95F, 1.05F, 0.97F, 1.05F, 0.97F, 1.05F, 0.95F, 1.05F, 1.0F, 1.0F, 1.0F } }, // bell
            { { 6.0F, 0.0F, 0.0F, 1.0F, 0.0F, 2.0F, 6.0F, 0.0F, 0.0F, 1.0F, 0.0F, -2.0F, 6.0F, 0.0F, 0.0F }, null, { 1.06F, 0.96F, 1.06F, 0.96F, 1.05F, 0.96F, 1.06F, 0.96F, 1.06F, 0.96F, 1.05F, 0.96F, 1.06F, 0.96F, 1.06F } }, // skirt
            { null, null, { 1.0F, 1.0F, 1.0F, 1.12F, 1.12F, 1.12F, 1.0F, 1.0F, 1.0F, 1.12F, 1.12F, 1.12F, 1.0F, 1.0F, 1.0F } }, // core
            { { 9.0F, 0.0F, 2.0F, 5.0F, 0.0F, 0.0F, 9.0F, 0.0F, -2.0F, 5.0F, 0.0F, 0.0F, 9.0F, 0.0F, 2.0F }, null, null }, // chime
            { { 18.0F, 0.0F, 2.0F, 10.0F, 0.0F, 0.0F, 18.0F, 0.0F, -2.0F, 10.0F, 0.0F, 0.0F, 18.0F, 0.0F, 2.0F }, null, null }, // tendrils
        },
        { // STARTLE
            { { 0.0F, 0.0F, 0.0F, -4.0F, 0.0F, 0.0F, 10.0F, 0.0F, 0.0F, 6.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F }, { 0.0F, 0.0F, 0.0F, 0.0F, -0.35F, 0.0F, 0.0F, 1.15F, 0.0F, 0.0F, 1.35F, 0.0F, 0.0F, 0.0F, 0.0F }, { 1.0F, 1.0F, 1.0F, 1.1F, 0.85F, 1.1F, 0.88F, 1.22F, 0.88F, 0.94F, 1.1F, 0.94F, 1.0F, 1.0F, 1.0F } }, // body
            { { 0.0F, 0.0F, 0.0F, 3.0F, 0.0F, 0.0F, -4.0F, 0.0F, 0.0F, -2.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F }, null, { 1.0F, 1.0F, 1.0F, 1.04F, 0.93F, 1.04F, 0.92F, 1.12F, 0.92F, 0.97F, 1.05F, 0.97F, 1.0F, 1.0F, 1.0F } }, // bell
            { { 0.0F, 0.0F, 0.0F, -3.0F, 0.0F, 0.0F, 8.0F, 0.0F, 0.0F, 4.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F }, null, { 1.0F, 1.0F, 1.0F, 1.18F, 0.92F, 1.18F, 0.82F, 1.12F, 0.82F, 0.94F, 1.05F, 0.94F, 1.0F, 1.0F, 1.0F } }, // skirt
            { null, null, { 1.0F, 1.0F, 1.0F, 1.25F, 1.25F, 1.25F, 0.8F, 0.8F, 0.8F, 1.0F, 1.0F, 1.0F, 1.0F, 1.0F, 1.0F } }, // core
            { { 0.0F, 0.0F, 0.0F, -12.0F, 0.0F, 0.0F, 22.0F, 0.0F, 0.0F, 10.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F }, null, null }, // chime
            { { 0.0F, 0.0F, 0.0F, -8.0F, 0.0F, 0.0F, 28.0F, 0.0F, 0.0F, 12.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F }, null, null }, // tendrils
        },
    };

    private EchoWispAnimations() {
    }

    public static float durationTicks(int clip) {
        float[] times = TIMES[clip];
        return times[times.length - 1];
    }

    public static boolean isLooping(int clip) {
        return clip == IDLE || clip == FLY;
    }

    public static void sample(int clip, int bone, int channel, float ticks, float[] out) {
        float[] track = TRACKS[clip][bone][channel];
        if (track == null) {
            float neutral = channel == SCALE ? 1.0F : 0.0F;
            out[0] = neutral;
            out[1] = neutral;
            out[2] = neutral;
            return;
        }
        float[] times = TIMES[clip];
        float duration = times[times.length - 1];
        if (clip == STARTLE) {
            if (ticks < 0.0F) {
                ticks = 0.0F;
            } else if (ticks > duration) {
                ticks = duration;
            }
        } else {
            ticks = ticks % duration;
            if (ticks < 0.0F) {
                ticks += duration;
            }
        }
        int last = times.length - 1;
        int index = 0;
        while (index < last - 1 && ticks >= times[index + 1]) {
            index++;
        }
        float t0 = times[index];
        float t1 = times[index + 1];
        float f = (ticks - t0) / (t1 - t0);
        if (f < 0.0F) {
            f = 0.0F;
        } else if (f > 1.0F) {
            f = 1.0F;
        }
        int a = index * 3;
        int b = a + 3;
        out[0] = track[a] + (track[b] - track[a]) * f;
        out[1] = track[a + 1] + (track[b + 1] - track[a + 1]) * f;
        out[2] = track[a + 2] + (track[b + 2] - track[a + 2]) * f;
    }
}
