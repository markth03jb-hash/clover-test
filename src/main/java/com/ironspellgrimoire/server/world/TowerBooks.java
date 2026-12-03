package com.ironspellgrimoire.server.world;


import com.ironspellgrimoire.IronSpellGrimoire;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Display;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * The grimoires floating in a Grimoire Tower's hall (item displays tagged "grimoire_tower_book", placed by the
 * structure - tools/grimoire_tower.py) aren't left hanging still: each one bobs, drifts in a small slow circle round
 * where it was placed and turns, every book on its own beat. Only position and facing move - the displays stay where
 * the structure put them, so nothing builds up over time.
 */
@Mod.EventBusSubscriber(modid = IronSpellGrimoire.MODID)
public final class TowerBooks {
    private TowerBooks() {}

    public static final String TAG = "grimoire_tower_book";

    private record Book(Display.ItemDisplay e, Vec3 home, float yaw0, double phase) {}
    private static final List<Book> BOOKS = new ArrayList<>();

    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent e) {
        if (e.getLevel().isClientSide() || !(e.getEntity() instanceof Display.ItemDisplay d) || !d.getTags().contains(TAG)) return;
        for (Book b : BOOKS) if (b.e == d) return;
        Vec3 home = d.getPersistentData().contains("isg_home_y")
                ? new Vec3(d.getPersistentData().getDouble("isg_home_x"), d.getPersistentData().getDouble("isg_home_y"), d.getPersistentData().getDouble("isg_home_z"))
                : d.position();
        d.getPersistentData().putDouble("isg_home_x", home.x);   // remembered, so a reload doesn't start from wherever it had drifted
        d.getPersistentData().putDouble("isg_home_y", home.y);
        d.getPersistentData().putDouble("isg_home_z", home.z);
        BOOKS.add(new Book(d, home, d.getYRot(), (d.getId() * 0.618) % 1.0 * Math.PI * 2));
    }

    @SubscribeEvent
    public static void onTick(TickEvent.LevelTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.level instanceof ServerLevel sl) || BOOKS.isEmpty()) return;
        long now = sl.getGameTime();
        for (int i = BOOKS.size() - 1; i >= 0; i--) {
            Book b = BOOKS.get(i);
            Entity d = b.e;
            if (d.isRemoved()) { BOOKS.remove(i); continue; }
            if (d.level() != sl) continue;
            double t = now * 0.05 + b.phase;
            Vec3 at = b.home.add(Math.cos(t * 0.6) * 0.35, Math.sin(t * 1.3) * 0.25, Math.sin(t * 0.6) * 0.35);
            d.setPos(at.x, at.y, at.z);
            d.setYRot((float) (b.yaw0 + now * 1.5 + b.phase * 40) % 360f);
            d.setXRot((float) (Math.sin(t) * 12));
        }
    }
}
