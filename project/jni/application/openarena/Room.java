package com.mukocode.arbede;

import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.UnknownHostException;

final class Room {
    static final int[] MODES = {0, 3, 4, 1};
    static final int GRAVITY_LOW = 300, GRAVITY_NORMAL = 800, GRAVITY_HIGH = 1200;
    static final int SPEED_NORMAL = 320, SPEED_FAST = 480, SPEED_SUPER = 640;
    static final int[] GRAVITIES = {GRAVITY_LOW, GRAVITY_NORMAL, GRAVITY_HIGH};
    static final int[] SPEEDS = {SPEED_NORMAL, SPEED_FAST, SPEED_SUPER};

    int mode, bots = 3, skill = 3, score = 15, minutes = 10;
    int gravity = GRAVITY_NORMAL, speed = SPEED_NORMAL;
    boolean god, noclip, giveAll;
    String map;

    static String name(String value) {
        String text = value.trim();
        if (!text.matches("[\\p{L}\\p{N} _.-]{1,24}")) throw new IllegalArgumentException();
        return text;
    }

    private static void validateMap(String map) {
        if (map == null || !map.matches("[a-z0-9_+-]{1,54}")) throw new IllegalArgumentException();
    }

    private void validateCommon() {
        validateMap(map);
        if ((mode != 0 && mode != 3 && mode != 4 && mode != 1) ||
                bots < 0 || bots > 12 || skill < 1 || skill > 5 || score < 0 || minutes < 0)
            throw new IllegalArgumentException();
    }

    /** Normal Mod (Klasik Modlar) and LAN Host: cheat-free map launch with standard physics. */
    String start(String host) {
        validateCommon();
        StringBuilder cmd = new StringBuilder("set dedicated 0\nset sv_public 0\nset sv_pure 0\n")
                .append("set sv_privateClients 0\nset g_password \"\"\n")
                .append("set sv_maxclients ").append(host == null ? bots + 1 : 16)
                .append("\nset bot_enable 1\nset bot_minplayers 0\nset bot_autominplayers 0\nset g_teamAutoJoin 1\nset g_gametype ").append(mode)
                .append("\nset fraglimit ").append(score).append("\nset capturelimit ").append(score)
                .append("\nset timelimit ").append(minutes).append("\nset g_spSkill ").append(skill)
                .append("\nset g_gravity ").append(GRAVITY_NORMAL)
                .append("\nset g_speed ").append(SPEED_NORMAL).append('\n');
        if (host != null) cmd.append("set sv_hostname \"").append(name(host)).append("\"\n");
        cmd.append("wait 2\nmap ").append(map).append('\n');
        if (bots > 0) cmd.append("wait 3\n");
        for (int i = 0; i < bots; i++) {
            cmd.append("addbot @").append(i).append(' ').append(skill).append('\n');
        }
        return cmd.toString();
    }

    /** Normal Mod (Turnuva / Aşamalar): cheat-free GT_SINGLE_PLAYER launch with stock bots and physics. */
    static String startTier(String tierMap, int tierSkill) {
        validateMap(tierMap);
        if (tierSkill < 1 || tierSkill > 5) throw new IllegalArgumentException();
        return "set dedicated 0\nset sv_public 0\nset sv_pure 0\n"
                + "set sv_privateClients 0\nset g_password \"\"\n"
                + "set sv_maxclients 8\n"
                + "set bot_enable 1\nset bot_minplayers 0\nset bot_autominplayers 0\n"
                + "set g_doWarmup 0\nset g_gametype 2\n"
                + "set g_spSkill " + tierSkill + "\n"
                + "set g_gravity " + GRAVITY_NORMAL + "\n"
                + "set g_speed " + SPEED_NORMAL + "\n"
                + "wait 2\nmap " + tierMap + "\n";
    }

    /** Özel Oda (Yaratıcı / Serbest Mod): devmap launch with sandbox physics and optional bots. */
    String startCreative() {
        validateCommon();
        if ((gravity != GRAVITY_LOW && gravity != GRAVITY_NORMAL && gravity != GRAVITY_HIGH) ||
                (speed != SPEED_NORMAL && speed != SPEED_FAST && speed != SPEED_SUPER))
            throw new IllegalArgumentException();
        StringBuilder cmd = new StringBuilder("set dedicated 0\nset sv_public 0\nset sv_pure 0\n")
                .append("set sv_privateClients 0\nset g_password \"\"\n")
                .append("set sv_maxclients ").append(bots + 1)
                .append("\nset bot_enable 1\nset bot_minplayers 0\nset bot_autominplayers 0\nset g_teamAutoJoin 1\nset g_gametype ").append(mode)
                .append("\nset fraglimit ").append(score).append("\nset capturelimit ").append(score)
                .append("\nset timelimit ").append(minutes).append("\nset g_spSkill ").append(skill)
                .append("\nset g_gravity ").append(gravity)
                .append("\nset g_speed ").append(speed)
                .append("\nwait 2\ndevmap ").append(map).append('\n');
        if (bots > 0) cmd.append("wait 3\n");
        for (int i = 0; i < bots; i++) {
            cmd.append("addbot @").append(i).append(' ').append(skill).append('\n');
        }
        return cmd.toString();
    }

    /** Client commands executed once the player spawns into an Özel Oda match. */
    String creativeEntryCommands() {
        StringBuilder cmd = new StringBuilder();
        if (god) cmd.append("god\n");
        if (noclip) cmd.append("noclip\n");
        if (giveAll) cmd.append("give all\n");
        return cmd.toString();
    }

    static String resetProgress() {
        return "arbede_resetsp\n";
    }

    static String connect(String address, boolean localAllowed) {
        String target = address.trim();
        int split = target.lastIndexOf(':');
        if (split <= 0 || !target.substring(split + 1).matches("[0-9]{1,5}"))
            throw new IllegalArgumentException();
        int port = Integer.parseInt(target.substring(split + 1));
        if (port == 0 || port > 65535) throw new IllegalArgumentException();
        String ip = target.substring(0, split);
        if (ip.matches("\\[[0-9a-fA-F:]+(%[0-9]+)?\\]")) {
            try {
                if (!ip.contains(":") || !(InetAddress.getByName(ip) instanceof Inet6Address))
                    throw new IllegalArgumentException();
            } catch (UnknownHostException invalid) {
                throw new IllegalArgumentException(invalid);
            }
        } else {
            if (!ip.matches("[0-9]{1,3}(\\.[0-9]{1,3}){3}")) throw new IllegalArgumentException();
            for (String part : ip.split("\\.")) if (Integer.parseInt(part) > 255) throw new IllegalArgumentException();
        }
        if (!localAllowed) {
            try {
                InetAddress peer = InetAddress.getByName(ip);
                if (peer.isSiteLocalAddress() || peer.isLinkLocalAddress() || peer.isMulticastAddress()
                        || (peer instanceof Inet6Address && (peer.getAddress()[0] & 0xfe) == 0xfc))
                    throw new SecurityException();
            } catch (UnknownHostException invalid) {
                throw new IllegalArgumentException(invalid);
            }
        }
        return "connect " + target + "\n";
    }
}
