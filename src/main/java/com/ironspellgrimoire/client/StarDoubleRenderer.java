package com.ironspellgrimoire.client;

import com.ironspellgrimoire.entity.StarDouble;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.resources.ResourceLocation;

/**
 * The Star Double: its challenger's own skin, darkened to midnight blue, with the starfield (gold specks, a
 * constellation across the chest, burning white-gold eyes - textures/entity/star_double_stars.png, tools/stellar_assets.py)
 * glowing full-bright over it. Its three turning stars are drawn as FX (server/StarDoubleAI).
 */
public class StarDoubleRenderer extends BossRenderer<StarDouble> {
    static final ResourceLocation STARS = new ResourceLocation("iron_spell_grimoire", "textures/entity/star_double_stars.png");

    public StarDoubleRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, "reflection", false, 1.0F);
        addLayer(new Night(this));
        addLayer(new Starfield(this));
    }

    @Override
    public ResourceLocation getTextureLocation(StarDouble e) {
        java.util.UUID o = e.owner();
        var conn = Minecraft.getInstance().getConnection();
        if (o != null && conn != null) {
            PlayerInfo pi = conn.getPlayerInfo(o);
            if (pi != null) return pi.getSkinLocation();
        }
        return DefaultPlayerSkin.getDefaultSkin(o != null ? o : e.getUUID());
    }

    /** The body itself is drawn by the layers (night-tinted), not as a plain skin. */
    @Override protected RenderType getRenderType(StarDouble e, boolean visible, boolean translucent, boolean glowing) { return null; }

    /** The skin, darkened to the blue of a night sky. */
    static final class Night extends RenderLayer<StarDouble, PlayerModel<StarDouble>> {
        private final StarDoubleRenderer r;
        Night(StarDoubleRenderer r) { super(r); this.r = r; }
        @Override
        public void render(PoseStack ps, MultiBufferSource buf, int light, StarDouble e, float limb, float amount, float pt, float age, float yaw, float pitch) {
            if (e.isInvisible()) return;
            getParentModel().renderToBuffer(ps, buf.getBuffer(RenderType.entityCutoutNoCull(r.getTextureLocation(e))), light,
                    LivingEntityRenderer.getOverlayCoords(e, 0F), 0.24F, 0.32F, 0.82F, 1F);
        }
    }

    /** The stars on it, glowing in the dark. */
    static final class Starfield extends RenderLayer<StarDouble, PlayerModel<StarDouble>> {
        Starfield(RenderLayerParent<StarDouble, PlayerModel<StarDouble>> p) { super(p); }
        @Override
        public void render(PoseStack ps, MultiBufferSource buf, int light, StarDouble e, float limb, float amount, float pt, float age, float yaw, float pitch) {
            if (e.isInvisible()) return;
            float tw = 0.8F + 0.2F * (float) Math.sin(age * 0.15F);
            getParentModel().renderToBuffer(ps, buf.getBuffer(RenderType.eyes(STARS)), 0xF000F0, net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY, tw, tw, tw, 1F);
        }
    }
}
