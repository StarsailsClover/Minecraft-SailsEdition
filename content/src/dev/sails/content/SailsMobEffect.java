package dev.sails.content;

import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;

/** Minimal marker effect; behaviour hooks reference these registered effects by key. */
public final class SailsMobEffect extends MobEffect {
    public SailsMobEffect(MobEffectCategory category, int color) {
        super(category, color);
    }
}