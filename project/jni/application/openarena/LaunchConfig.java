package com.mukocode.arbede;

import java.util.function.Function;

import static com.mukocode.arbede.GameOptions.*;

/** SDL tokenizes on spaces. Keep user text out of argv and emit only known commands. */
final class LaunchConfig {
    private final Function<String, String> read;
    private final StringBuilder args = new StringBuilder("SDL_app");
    private final StringBuilder cfg = new StringBuilder();

    LaunchConfig(String route, Function<String, String> read) {
        this.read = read;
        args.append(" +set cg_thirdPerson 0 +set cg_thirdPersonConfigOptionInSettings 0")
                .append(" +set cg_fovAspectAdjust 1 +set r_mode -2 +set r_customPixelAspect 1 +set r_fullscreen 1");
        args.append(" +set net_enabled ").append(MATCH.equals(route) || CAREER.equals(route) ? 0 : 3);
        if (CLASSIC.equals(route)) return;

        // Latched renderer settings must precede renderer initialization.
        for (String key : PLAYER.keySet()) {
            String value = numeric(key);
            if (key.startsWith("r_")) args.append(" +set ").append(key).append(' ').append(value);
            else set(key, value);
        }
        set("name", name("name"));
        set("model", id("model"));
        set("headmodel", id("model"));
        set("cg_gibs", numeric("cg_blood"));
        set("com_blood", numeric("cg_blood"));
        set("cg_differentCrosshairs", "0");
        set("rate", "25000");
        set("arbede_launcher", "1");
        // The original UI registers g_spSkill with CVAR_LATCH.
        if (MATCH.equals(route) || LAN.equals(route) || CAREER.equals(route))
            args.append(" +set g_spSkill ").append(numeric("g_spSkill"));
        if (MATCH.equals(route) || LAN.equals(route)) {
            local(LAN.equals(route));
        } else if (CAREER.equals(route)) {
            args.append(" +set bot_enable 1 +set g_gametype 2");
            set("bot_minplayers", "0");
            cfg.append("arbede_career\n");
        } else if (SERVERS.equals(route)) {
            // UIAS_GLOBAL1. The UI treats index 1 as local discovery first.
            args.append(" +set ui_browserMaster 4 +set ui_browserGameType 0");
            cfg.append("arbede_servers\n");
        } else if (JOIN.equals(route)) {
            String target = get("ip").trim();
            if (!address(target)) throw new IllegalArgumentException("ip");
            cfg.append("connect ").append(target).append('\n');
        } else {
            throw new IllegalArgumentException("route");
        }
        args.append(" +exec arbede_launch.cfg");
    }

    private void local(boolean lan) {
        int mode = Integer.parseInt(numeric("g_gametype"));
        int clients = lan ? Integer.parseInt(numeric("sv_maxclients")) : 16;
        int bots = Integer.parseInt(numeric("bots"));
        if (mode < 0 || mode == 2 || mode >= MODES.length || clients < 2 || clients > 16
                || bots < 0 || bots > 15) throw new IllegalArgumentException("match");
        args.append(" +set dedicated 0 +set sv_pure 0 +set sv_public 0 +set bot_enable 1")
                .append(" +set g_gametype ").append(mode).append(" +set sv_maxclients ").append(clients);
        if (lan) {
            args.append(" +set net_port 27960");
            set("sv_hostname", name("sv_hostname"));
        }
        set("arbede_match", "1");
        set("g_teamAutoJoin", "1");
        set("g_doWarmup", "0");
        set("bot_autominplayers", "0");
        set("bot_minplayers", "0");
        for (String key : RULES.keySet()) set(key, numeric(key));
        boolean frag = mode < 4 || mode == 10;
        set("fraglimit", frag ? numeric("score") : "0");
        set("capturelimit", frag ? "0" : numeric("score"));
        cfg.append("map ").append(id("map")).append('\n');
        // Fill after worldspawn. Include the host once and leave a LAN slot for a friend.
        int limit = mode == 1 ? 2 : clients;
        int target = Math.min(bots + 1, Math.min(limit, lan ? clients - 1 : clients));
        set("bot_minplayers", target <= 1 ? "0" : Integer.toString(target));
    }

    private String get(String key) {
        String value = read.apply(key);
        return value == null ? initial(key) : value;
    }

    private String numeric(String key) {
        String value = get(key);
        if (!value.matches("[0-9]{1,5}(\\.[0-9]{1,2})?")) throw new IllegalArgumentException(key);
        return value;
    }

    private String id(String key) {
        String value = get(key);
        if (!value.matches("[a-zA-Z0-9_-]{1,48}")) throw new IllegalArgumentException(key);
        return value;
    }

    private String name(String key) {
        String value = get(key).replaceAll("[^\\p{L}0-9 _.-]", "").trim();
        return value.isEmpty() ? initial(key) : value;
    }

    private void set(String key, String value) {
        cfg.append("set ").append(key).append(" \"").append(value).append("\"\n");
    }

    String arguments() { return args.toString(); }
    String script() { return cfg.toString(); }
}
