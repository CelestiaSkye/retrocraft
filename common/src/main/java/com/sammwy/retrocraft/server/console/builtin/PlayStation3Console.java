package com.sammwy.retrocraft.server.console.builtin;

import com.sammwy.retrocraft.roms.discovery.DiscoveryStrategy;
import com.sammwy.retrocraft.server.console.*;

/** PlayStation 3 using the RPCS3 Libretro core. */
public final class PlayStation3Console extends DockedConsole {
    public static final GameSystem SYSTEM =
            GameSystem.of(
                    "ps3",
                    MediaKind.DISC,
                    DiscoveryStrategy.extension("sfb", "sfo")
                            .inDir("ps3", "playstation 3", "playstation3")
                            .or(DiscoveryStrategy.extension("iso", "pkg", "bin", "self", "elf")
                                    .inDir("ps3", "playstation 3", "playstation3")),
                    BiosRequirement.filesInSystemDirectory(
                            "PS3 system firmware", "rpcs3", "PS3UPDAT.PUP"),
                    "rpcs3");

    public PlayStation3Console() {
        super("ps3", "PlayStation 3", SYSTEM, new Bounds(1, 2.01, 15, 13.5, 4.69));
    }
}
