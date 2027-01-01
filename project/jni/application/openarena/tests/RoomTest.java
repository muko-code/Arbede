package com.mukocode.arbede;

import java.io.ByteArrayInputStream;
import static com.mukocode.arbede.GameSettings.*;

public final class RoomTest {
    private static void rejects(Runnable task) {
        try {
            task.run();
            throw new AssertionError("Invalid command accepted");
        } catch (IllegalArgumentException expected) {
            assert expected != null;
        }
    }

    public static void main(String[] args) throws Exception {
        // 1. Normal Mod (Klasik Modlar) & LAN Host: cheat-free map with standard physics.
        Room r = new Room();
        r.map = "oa_ctf4ish";
        r.skill = 5;
        for (int mode : Room.MODES) {
            r.mode = mode;
            for (int count = 0; count <= 12; ++count) {
                r.bots = count;
                String cmd = r.start("Çelik Oda");
                assert cmd.contains("set sv_hostname \"Çelik Oda\"");
                assert cmd.contains("set g_gametype " + mode + "\nset fraglimit 15\nset capturelimit 15\n"
                        + "set timelimit 10\nset g_spSkill 5\nset g_gravity 800\nset g_speed 320\n");
                assert cmd.contains("set bot_enable 1\nset bot_minplayers 0");
                assert cmd.lines().filter(line -> line.startsWith("addbot ")).count() == count;
                assert cmd.contains("map oa_ctf4ish\n") && !cmd.contains("devmap ");
                if (count > 0) assert cmd.contains("map oa_ctf4ish\nwait 3\naddbot @0 5");
            }
        }
        assert r.start(null).contains("set sv_maxclients 13\n");
        rejects(() -> r.start("Test;quit"));
        r.map = "oa_dm1\nquit";
        rejects(() -> r.start(null));

        // 2. Normal Mod (Turnuva / Aşamalar): cheat-free map with GT_SINGLE_PLAYER & stock physics.
        String tierCmd = Room.startTier("aggressor", 3);
        assert tierCmd.contains("set g_gametype 2\n");
        assert tierCmd.contains("set g_spSkill 3\n");
        assert tierCmd.contains("set g_gravity 800\nset g_speed 320\n");
        assert tierCmd.contains("wait 2\nmap aggressor\n") && !tierCmd.contains("devmap ");
        assert !tierCmd.contains("addbot ");
        assert Room.resetProgress().equals("arbede_resetsp\n");
        rejects(() -> Room.startTier("aggressor;quit", 3));
        rejects(() -> Room.startTier("aggressor", 0));
        rejects(() -> Room.startTier("aggressor", 6));

        // 3. Özel Oda (Yaratıcı / Serbest Mod): devmap, 0 bot, unlimited score/time, sandbox physics & cheats.
        Room creative = new Room();
        creative.map = "am_lavaarena";
        creative.mode = 0;
        creative.bots = 0;
        creative.skill = 2;
        creative.score = 0;
        creative.minutes = 0;
        creative.gravity = Room.GRAVITY_LOW;
        creative.speed = Room.SPEED_SUPER;
        creative.god = true;
        creative.noclip = true;
        creative.giveAll = true;
        String creativeCmd = creative.startCreative();
        assert creativeCmd.contains("set sv_maxclients 1\n");
        assert creativeCmd.contains("set fraglimit 0\nset capturelimit 0\nset timelimit 0\n");
        assert creativeCmd.contains("set g_gravity 300\nset g_speed 640\n");
        assert creativeCmd.contains("wait 2\ndevmap am_lavaarena\n");
        assert !creativeCmd.contains("\nmap ");
        assert !creativeCmd.contains("addbot ");
        assert creative.creativeEntryCommands().equals("god\nnoclip\ngive all\n");

        creative.god = false;
        creative.noclip = false;
        creative.giveAll = false;
        creative.bots = 4;
        creative.gravity = Room.GRAVITY_HIGH;
        creative.speed = Room.SPEED_FAST;
        String creativeBotsCmd = creative.startCreative();
        assert creativeBotsCmd.contains("set g_gravity 1200\nset g_speed 480\n");
        assert creativeBotsCmd.contains("devmap am_lavaarena\nwait 3\naddbot @0 2\n");
        assert creativeBotsCmd.lines().filter(line -> line.startsWith("addbot ")).count() == 4;
        assert creative.creativeEntryCommands().isEmpty();

        // Returning to Normal Mod always resets gravity and speed to stock defaults (800 / 320).
        creative.gravity = Room.GRAVITY_LOW;
        creative.speed = Room.SPEED_SUPER;
        String backToNormal = creative.start(null);
        assert backToNormal.contains("set g_gravity 800\nset g_speed 320\n");
        assert backToNormal.contains("wait 2\nmap am_lavaarena\n") && !backToNormal.contains("devmap ");
        assert Room.startTier("oa_dm1", 2).contains("set g_gravity 800\nset g_speed 320\n");

        creative.gravity = 999;
        rejects(creative::startCreative);
        creative.gravity = Room.GRAVITY_NORMAL;
        creative.speed = 999;
        rejects(creative::startCreative);

        // 4. Direct connect & LAN permission validation.
        assert Room.connect("192.168.1.12:27960", true).equals("connect 192.168.1.12:27960\n");
        assert Room.connect("[::1]:27960", true).contains("[::1]");
        try {
            Room.connect("192.168.1.12:27960", false);
            throw new AssertionError("LAN permission bypassed");
        } catch (SecurityException denied) {
            assert Room.connect("203.0.113.1:27960", false).startsWith("connect ");
        }
        for (String invalid : new String[]{"1.1.1.1:65536","1.1.1.1:0","300.1.1.1:80","1.2.3.4:80;quit"})
            rejects(() -> Room.connect(invalid, true));

        // 5. Settings draft commands.
        String[] snapshot = new String[values().length];
        for (GameSettings s : values()) snapshot[s.ordinal()] = s.fallback;
        snapshot[FOV.ordinal()] = "100";
        Draft d = new Draft(String.join("\n", snapshot));
        assert keys().split("\n").length == values().length;
        assert d.number(FOV) == 100 && d.commands().isEmpty();
        d.put(FOV, "95");
        d.put(VOLUME, "0.4");
        d.put(MODEL, "ayumi");
        assert !d.restartNeeded() && d.commands().contains("seta cg_fov \"95\"");
        assert d.commands().contains("seta s_volume \"0.4\"") && d.commands().contains("seta headmodel ayumi");
        d.put(ANISO, "1");
        assert d.get(ANISO_ENABLED).equals("0") && d.commands().endsWith("vid_restart\n");
        d.put(PLAYER, "x\";quit");
        rejects(d::commands);

        // 6. HUD bounds and TGA decoder.
        TouchAxes axes = new TouchAxes(new ControlConfig());
        axes.layout(2400, 1080, 3, 90, 50, 0, 40);
        for (int id : new int[]{ControlConfig.PAUSE, ControlConfig.SCORES, ControlConfig.GEAR})
            assert axes.notificationTop(1080) > (axes.y[id] + axes.radius[id]) * 480 / 1080;
        byte[] data = new byte[22];
        data[2] = 10;
        data[12] = 2;
        data[14] = 1;
        data[16] = 24;
        data[18] = (byte)129;
        data[21] = (byte)255;
        Tga tga = new Tga(new ByteArrayInputStream(data));
        assert tga.width == 2 && tga.pixels[0] == 0xffff0000 && tga.pixels[1] == 0xffff0000;
        System.out.println("Rooms, creative mode, tiers, settings, TGA and HUD bounds passed");
    }
}
