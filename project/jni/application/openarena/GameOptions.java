package com.mukocode.arbede;

import java.util.LinkedHashMap;
import java.util.Map;

/** One set of defaults for the launcher, reset dialog and engine hand-off. */
final class GameOptions {
    static final String MATCH = "match", LAN = "lan", CAREER = "career", JOIN = "join",
            SERVERS = "servers", CLASSIC = "classic", SDL = "sdl";
    static final String[] MODES = {
        "Herkes Tek", "Düello 1v1", "Kariyer", "Takım Çatışması", "Bayrak Kapmaca",
        "Tek Bayrak", "Üs Yıkımı", "Hasatçı", "Eleme — Takım", "Bayraklı Eleme",
        "Son Kalan", "Çifte Hâkimiyet", "Bölge Kontrolü"
    };
    static final String[] DESCRIPTIONS = {
        "En çok rakibi sen indir.", "Tek rakip, tek kazanan.", "",
        "Takımına skor kazandır.", "Rakip bayrağı üssüne getir.",
        "Orta bayrağı rakip üsse taşı.", "Rakibin dikilitaşını yık.",
        "Kafataslarını rakip üsse götür.", "Rauntta tüm rakipleri ele.",
        "Elenmeden bayrağı kap.", "Son hayatta kalan ol.",
        "İki noktayı aynı anda tut.", "Bölgeleri tutarak puan topla."
    };
    static final String[] SKILLS = {"Acemi", "Normal", "Sert", "Usta", "Kâbus"};
    static final Map<String, String> PLAYER = defaults(
            "color1 4 color2 4 cg_forcemodel 0 com_maxfps 60 cg_fov 95 r_gamma 1.2 r_picmip 0 "
            + "r_dynamiclight 1 r_fastsky 0 sensitivity 5 cg_autoswitch 1 cg_hitBeep 2 cg_drawGun 1 "
            + "cg_drawCrosshair 1 cg_crosshairSize 24 cg_crosshairHealth 1 cg_drawFPS 0 cg_drawTimer 0 "
            + "cg_drawSpeed 0 cg_simpleItems 0 cg_blood 1 s_volume 0.8 s_musicvolume 0.4 "
            + "cl_allowDownload 1 cg_delag 1");
    static final Map<String, String> RULES = defaults(
            "g_instantgib 0 g_rockets 0 g_vampire 0 g_regen 0 g_gravity 800 g_speed 320 "
            + "g_friendlyFire 0 bot_nochat 0 timelimit 10");
    private static final Map<String, String> OTHER = defaults(
            "g_gametype 0 g_spSkill 2 map oa_dm1 bots 4 score 15 sv_maxclients 8 all 0 model sarge name Oyuncu");

    static String initial(String key) {
        if (PLAYER.containsKey(key)) return PLAYER.get(key);
        if (RULES.containsKey(key)) return RULES.get(key);
        if ("sv_hostname".equals(key)) return "Arbede Odası";
        return OTHER.getOrDefault(key, "");
    }

    private static Map<String, String> defaults(String pairs) {
        Map<String, String> result = new LinkedHashMap<>();
        String[] fields = pairs.split(" ");
        for (int i = 0; i < fields.length; i += 2) result.put(fields[i], fields[i + 1]);
        return result;
    }

    static int savedIndex(Object value, int count) {
        if (!(value instanceof Integer)) return 0;
        int index = (Integer) value;
        return index >= 0 && index < count ? index : 0;
    }

    // Older or restored preferences can have the wrong type or invalid array indices.
    static boolean validPreference(String key, Object value) {
        if (!PLAYER.containsKey(key) && !RULES.containsKey(key) && !OTHER.containsKey(key)
                && !"sv_hostname".equals(key) && !"ip".equals(key)) return true;
        if (!(value instanceof String)) return false;
        String text = (String) value;
        if ("name".equals(key) || "sv_hostname".equals(key) || "ip".equals(key)) return true;
        if ("model".equals(key) || "map".equals(key)) return text.matches("[a-zA-Z0-9_-]{1,48}");
        if (!text.matches("[0-9]{1,5}(\\.[0-9]{1,2})?")) return false;
        if ("g_vampire".equals(key) || "sensitivity".equals(key) || "r_gamma".equals(key)
                || "s_volume".equals(key) || "s_musicvolume".equals(key)) return true;
        if (text.contains(".")) return false;
        int index = Integer.parseInt(text);
        if ("g_gametype".equals(key)) return index != 2 && index < MODES.length;
        if ("g_spSkill".equals(key)) return index >= 1 && index <= SKILLS.length;
        return true;
    }

    static boolean address(String text) {
        if (!text.matches("[0-9]{1,3}(\\.[0-9]{1,3}){3}(:[0-9]{1,5})?")) return false;
        String[] parts = text.split(":");
        for (String n : parts[0].split("\\."))
            if (Integer.parseInt(n) > 255 || (n.length() > 1 && n.startsWith("0"))) return false;
        return parts.length == 1 || (Integer.parseInt(parts[1]) > 0 && Integer.parseInt(parts[1]) <= 65535);
    }
}
