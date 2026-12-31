package com.sammwy.retrocraft.server.console.builtin;

import com.sammwy.retrocraft.roms.discovery.DiscoveryStrategy;
import com.sammwy.retrocraft.server.console.*;

/** Nintendo Switch using the Suyu Libretro core (experimental). */
public final class NintendoSwitchConsole extends DockedConsole {
    public static final GameSystem SYSTEM =
            GameSystem.of(
                    "switch",
                    MediaKind.CARD,
                    DiscoveryStrategy.extension("xci", "nsp")
                            .inDir("switch", "nintendo switch"),
                    BiosRequirement.filesInSystemDirectory(
                            "Switch prod.keys", "suyu/keys", "prod.keys"),
                    "suyu");

    public NintendoSwitchConsole() {
        super("switch", "Nintendo Switch", SYSTEM, new Bounds(1, 2.01, 15, 13.5, 4.69));
    }
}
