package dev.sails.content;

import net.minecraft.client.core.registries.BuiltInClientRegistries;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.core.Registry;
import net.minecraft.resources.Identifier;

/** Client-only renderer registration hooked during BuiltInClientRegistries bootstrap. */
public final class SailsClient {
    private static boolean registered;

    private SailsClient() {
    }

    public static void setup() {
        if (registered) {
            return;
        }
        registered = true;

        EntityRendererProvider<EchoWisp> wispRenderer = context -> new EchoWispRenderer(context);
        EntityRendererProvider<EyeOfEcho> eyeRenderer =
                context -> new ThrownItemRenderer<>(context, 1.0F, true);
        EntityRendererProvider<VoidcrystalFrog> frogRenderer =
                context -> new VoidcrystalFrogRenderer(context);
        Registry.register(BuiltInClientRegistries.ENTITY_RENDERER,
                Identifier.fromNamespaceAndPath("sails", "echo_wisp"), wispRenderer);
        Registry.register(BuiltInClientRegistries.ENTITY_RENDERER,
                Identifier.fromNamespaceAndPath("sails", "eye_of_echo"), eyeRenderer);
        Registry.register(BuiltInClientRegistries.ENTITY_RENDERER,
                Identifier.fromNamespaceAndPath("sails", "voidcrystal_frog"), frogRenderer);
    }
}