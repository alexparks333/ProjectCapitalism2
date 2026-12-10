package com.alexh.capitalism.occupation;

import com.alexh.capitalism.core.WorldStart;
import com.alexh.capitalism.network.DraftStatePacket;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

// Jobs open when the game starts (Jobs.md > Picking your jobs, core/WorldStart): before /admin world start nobody picks a
// job (creative players can, to test). After it, anyone picks freely, late joiners included.
public final class JobGate {

    static final String WAIT = "Jobs open when the game starts: wait for the admin.";

    private JobGate() {
    }

    // Why this player can't pick a job right now, or null if they can.
    public static String blocked(ServerPlayer player) {
        if (player.isCreative() || WorldStart.started(player.level().getServer())) return null;
        return WAIT;
    }

    // The job screen's line and lock (both columns), sent at login, at the start and at a restart.
    public static void sync(ServerPlayer p) {
        String line = blocked(p) == null ? "" : WAIT;
        boolean locked = !line.isEmpty();
        PacketDistributor.sendToPlayer(p, new DraftStatePacket(line, locked, line, locked, WorldStart.started(p.level().getServer())));
    }
}
