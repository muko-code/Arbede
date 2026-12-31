package com.mukocode.arbede;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Enumeration;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** OpenArena's arena type tokens, in gametype_t order. */
final class ArenaCatalog {
    private static final String[] TYPES = ("ffa tourney single team ctf oneflag overload harvester "
            + "elimination ctfelimination lms dd dom").split(" ");
    // Android's ICU rejects a bare closing brace, even where desktop Java accepts it.
    private static final Pattern RECORD = Pattern.compile("\\{([^{}]*)\\}");
    private static final Pattern FIELD = Pattern.compile(
            "(?i)(?:^|\\s)\"?(map|type)\"?\\s+(?:\"([^\"]*)\"|([^\\s}]+))");
    private static final Pattern PLAYER = Pattern.compile("models/players/([a-z0-9_+-]{1,54})/lower\\.md3");
    static final int COLUMNS = 3;
    static final class Shot {
        final File pack;
        final String entry;
        Shot(File pack, String entry) { this.pack = pack; this.entry = entry; }
    }
    final Map<String, Shot> shots = new TreeMap<>();
    final Map<String, Integer> maps = new TreeMap<>();
    final Set<String> models = new TreeSet<>();
    private final Set<String> levels = new TreeSet<>();

    List<String> shelf(int mode) {
        List<String> result = new ArrayList<>();
        for (String map : maps.keySet())
            if (mode < 0 || supports(map, mode)) result.add(map);
        return result;
    }

    boolean supports(String map, int mode) {
        return (maps.getOrDefault(map, 0) & (1 << mode)) != 0;
    }

    private void add(String names, String types) {
        int bits = 0;
        for (String token : types.toLowerCase(Locale.ROOT).split("[,\\s]+")) {
            if (token.equals("1v1") || token.equals("tournament")) token = "tourney";
            if (token.equals("tdm")) token = "team";
            if (token.equals("obelisk")) token = "overload";
            for (int i = 0; i < TYPES.length; i++)
                if (TYPES[i].equals(token)) bits |= 1 << i;
        }
        for (String name : names.split(" "))
            maps.put(name, maps.getOrDefault(name, 0) | bits);
    }

    private void parse(String script) {
        Matcher records = RECORD.matcher(script.replaceAll("(?s)/\\*.*?\\*/|//[^\\r\\n]*", " "));
        while (records.find()) {
            Matcher fields = FIELD.matcher(records.group(1));
            String name = "", types = "ffa";
            while (fields.find()) {
                String value = fields.group(2) == null ? fields.group(3) : fields.group(2);
                if ("map".equalsIgnoreCase(fields.group(1))) name = value.toLowerCase(Locale.ROOT);
                else types = value;
            }
            if (name.matches("[a-z0-9_+-]{1,54}")) add(name, types);
        }
    }

    private void scan(File pack) throws IOException {
        try (ZipFile zip = new ZipFile(pack)) {
            Enumeration<? extends ZipEntry> entries = zip.entries();
            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                String path = entry.getName().toLowerCase(Locale.ROOT);
                if (path.startsWith("levelshots/") && (path.endsWith(".jpg") || path.endsWith(".tga")))
                    shots.put(path.substring(11, path.length() - 4), new Shot(pack, entry.getName()));
                if (path.startsWith("maps/") && path.endsWith(".bsp"))
                    levels.add(path.substring(5, path.length() - 4));
                Matcher player = PLAYER.matcher(path);
                if (player.matches()) models.add(player.group(1));
                if (!path.startsWith("scripts/") ||
                        !(path.endsWith(".arena") || path.equals("scripts/arenas.txt"))) continue;
                if (entry.getSize() <= 0 || entry.getSize() > 512 * 1024) continue;
                try (InputStream in = zip.getInputStream(entry)) {
                    if (in == null) continue; // Entry unavailable during a download or replacement.
                    byte[] data = new byte[(int) entry.getSize()];
                    new java.io.DataInputStream(in).readFully(data);
                    parse(new String(data, StandardCharsets.UTF_8));
                }
            }
        }
    }

    static ArenaCatalog read(File... directories) {
        ArenaCatalog catalog = new ArenaCatalog();
        for (File dir : directories) {
            File[] packs;
            try {
                packs = dir.listFiles((parent, name) -> name.toLowerCase(Locale.ROOT).endsWith(".pk3"));
            } catch (SecurityException unavailable) {
                continue;
            }
            if (packs == null) continue;
            Arrays.sort(packs);
            for (File pack : packs) {
                try {
                    catalog.scan(pack);
                } catch (IOException | IllegalArgumentException | SecurityException ignored) {
                    // A partial download must not hide the other packs.
                }
            }
        }
        if (!catalog.levels.isEmpty()) catalog.maps.keySet().retainAll(catalog.levels);
        if (catalog.maps.isEmpty() && catalog.levels.isEmpty()) catalog.defaults();
        // Include playable BSPs even when a pack ships no arena script.
        for (String id : catalog.levels)
            if (id.matches("[a-z0-9_+-]{1,54}")) catalog.maps.putIfAbsent(id, 0);
        if (catalog.models.isEmpty()) catalog.models.addAll(Arrays.asList(
                ("sarge ayumi jenna angelyss gargoyle grism kyonshi major smarine tony beret liz "
                + "nefilim penguin sergei").split(" ")));
        return catalog;
    }

    // Stock 0.8.8 map IDs and type groups, available before the first download.
    private void defaults() {
        add("ctf_compromise",
                "ctf oneflag elimination ctfelimination dd dom");
        add("am_icyhell am_lavactf am_lavactfxl am_mckinleyish2 am_thornish cbctf1"
                + " czest2ctf czest3ctf delta mlctf1beta oa_bases3 oa_bases7 oa_ctf2"
                + " oa_ctf4ish oa_reptctf11 oa_reptctf3 oa_spirit3 oasago1 oasago2 ps37ctf2"
                + " ps9ctf pul1ctf",
                "ctf oneflag overload harvester elimination ctfelimination dd");
        add("ctf_gate1 ctf_inyard hydronex2 oa_bases3p3ta oa_bases3plus3 oa_thor",
                "ctf oneflag overload harvester elimination ctfelimination dd dom");
        add("oa_dm2 oa_pvomit",
                "ffa lms");
        add("am_spacecont ce1m7 czest1tourney oa_shine suspended wrackdm17",
                "ffa single lms");
        add("am_underworks2 mlca1 oa_koth2",
                "ffa single team elimination lms dom");
        add("kaos2 oa_dm1 oa_dm3 oa_dm5 oa_koth1",
                "ffa single team lms");
        add("sleekgrinder",
                "ffa single team lms dom");
        add("am_underworks dm4ishv2 oa_bod",
                "ffa tourney lms");
        add("oa_dm1v2 oa_dm5v2",
                "ffa tourney lms dom");
        add("oa_minia",
                "ffa tourney single elimination lms dd");
        add("blitzkrieg3 dm6ish oa_dm4 oa_dm7 oa_rpg3dm2 pul1duel-oa slimefac",
                "ffa tourney single lms");
        add("aggressor am_lavaarena",
                "ffa tourney single lms dom");
        add("oa_shouse",
                "ffa tourney single team elimination lms dd dom");
        add("czest1dm",
                "ffa tourney single team elimination lms dom");
        add("am_galmevish2",
                "ffa tourney single team harvester elimination lms dd");
        add("pxlfan",
                "ffa tourney single team lms dom");
        add("am_harv-sod",
                "harvester");
    }
}
