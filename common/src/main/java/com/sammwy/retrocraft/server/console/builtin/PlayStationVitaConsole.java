package com.sammwy.retrocraft.server.console.builtin;

import com.sammwy.retrocraft.roms.discovery.DiscoveryStrategy;
import com.sammwy.retrocraft.server.console.*;

/** PlayStation Vita handheld using the Vita3K Libretro core. */
public final class PlayStationVitaConsole extends HandheldConsole {
    public static final GameSystem SYSTEM =
            GameSystem.of(
                    "vita",
                    MediaKind.CARD,
                    DiscoveryStrategy.extension("vpk")
                            .or(DiscoveryStrategy.extension("zip", "pkg", "bin", "pup")
                                    .inDir("vita", "psvita", "playstation vita")),
                    BiosRequirement.filesInSystemDirectory(
                            "PS Vita firmware", "vita3k", "PSP2UPDAT.PUP", "PSP2UPDAT_PREINST.PUP"),
                    "vita3k");

    public PlayStationVitaConsole() {
        super("vita", "PlayStation Vita", SYSTEM);
    }
}
