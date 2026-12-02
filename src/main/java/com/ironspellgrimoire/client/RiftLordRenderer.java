package com.ironspellgrimoire.client;

import com.ironspellgrimoire.entity.RiftLord;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

/** The Rift Lords, each in its own skin (textures/entity/rift_lord_N.png, tools/rift_lord_skins.py), a head taller than you. */
public class RiftLordRenderer extends BossRenderer<RiftLord> {
    private static final ResourceLocation[] TEX = {
            new ResourceLocation("iron_spell_grimoire", "textures/entity/rift_lord_0.png"),
            new ResourceLocation("iron_spell_grimoire", "textures/entity/rift_lord_1.png"),
            new ResourceLocation("iron_spell_grimoire", "textures/entity/rift_lord_2.png")};

    public RiftLordRenderer(EntityRendererProvider.Context ctx) { super(ctx, "rift_lord_0", false, 1.15F); }

    @Override public ResourceLocation getTextureLocation(RiftLord e) { return TEX[e.kind()]; }

    @Override protected void scale(RiftLord e, PoseStack ps, float pt) {
        float s = e.kind() == 0 ? 1.25F : e.kind() == 1 ? 1.1F : 1.3F;
        ps.scale(s, s, s);
    }
}
