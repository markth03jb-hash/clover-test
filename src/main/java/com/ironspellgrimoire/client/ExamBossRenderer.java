package com.ironspellgrimoire.client;

import com.ironspellgrimoire.entity.ExamBoss;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;

/** The Exam's bosses, each in its own skin (textures/entity/exam_*.png, tools/exam_boss_skins.py); their extras are client/ExamBossFx. */
public class ExamBossRenderer extends BossRenderer<ExamBoss> {
    private static final ResourceLocation[] TEX = {
            new ResourceLocation("iron_spell_grimoire", "textures/entity/exam_proctor.png"),
            new ResourceLocation("iron_spell_grimoire", "textures/entity/exam_archivist.png"),
            new ResourceLocation("iron_spell_grimoire", "textures/entity/exam_seal.png")};

    public ExamBossRenderer(EntityRendererProvider.Context ctx) { super(ctx, "exam_proctor", false, 1.15F); }

    @Override public ResourceLocation getTextureLocation(ExamBoss e) { return TEX[e.kind()]; }

    @Override protected void scale(ExamBoss e, PoseStack ps, float pt) {
        float s = e.kind() == 0 ? 1.3F : e.kind() == 1 ? 1.15F : 1.3F;
        ps.scale(s, s, s);
    }
}
