package com.ironspellgrimoire.network;

import java.util.function.Supplier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.network.NetworkEvent;

/** The grimoire screen -> server: 11 / 12 choose a Blood Grimoire spell's path (server/BloodPaths). */
public final class TreePackets {
    private TreePackets() {}

    public static class Act {
        public final int action;
        public final String id;
        public Act(int action, String id) { this.action = action; this.id = id; }
        public static void encode(Act p, FriendlyByteBuf b) { b.writeVarInt(p.action); b.writeUtf(p.id, 48); }
        public static Act decode(FriendlyByteBuf b) { return new Act(b.readVarInt(), b.readUtf(48)); }
        public static void handle(Act p, Supplier<NetworkEvent.Context> ctx) {
            ctx.get().enqueueWork(() -> {
                var sp = ctx.get().getSender();
                if (sp != null) com.ironspellgrimoire.server.progression.SkillTreeServer.act(sp, p.action, p.id);
            });
            ctx.get().setPacketHandled(true);
        }
    }
}
