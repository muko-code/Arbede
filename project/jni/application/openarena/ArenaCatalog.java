package com.mukocode.arbede;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Enumeration;
import java.util.LinkedHashMap;
import java.util.List;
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
            "(?i)(?:^|\\s)\"?(map|type|longname|special)\"?\\s+(?:\"([^\"]*)\"|([^\\s}]+))");
    private static final Pattern PLAYER = Pattern.compile("models/players/([a-z0-9_+-]{1,54})/lower\\.md3");
    static final int ROWS = 3;
    static final int ARENAS_PER_TIER = 4;

    /** Pure geometry for the 3-row horizontal map carousel: zero vertical clip + right-edge peek. */
    static final class GridMetrics {
        final int rows, columns, cardW, cardH, hPad, vPad, hGap, vGap, totalW, totalH, visibleCols, peekPx;

        private GridMetrics(int rows, int columns, int cardW, int cardH, int hPad, int vPad,
                            int hGap, int vGap, int totalW, int totalH, int visibleCols, int peekPx) {
            this.rows = rows;
            this.columns = columns;
            this.cardW = cardW;
            this.cardH = cardH;
            this.hPad = hPad;
            this.vPad = vPad;
            this.hGap = hGap;
            this.vGap = vGap;
            this.totalW = totalW;
            this.totalH = totalH;
            this.visibleCols = visibleCols;
            this.peekPx = peekPx;
        }

        static GridMetrics compute(int availW, int availH, int hPad, int vPad, int hGap, int vGap, int itemCount) {
            int rows = ROWS;
            int cols = itemCount <= 0 ? 0 : (itemCount + rows - 1) / rows;
            int innerH = Math.max(rows, availH - 2 * vPad - (rows - 1) * vGap);
            int cardH = innerH / rows;
            int usableW = Math.max(1, availW - hPad);
            float idealW = cardH * 1.70f;
            float exact = usableW / (idealW + hGap);
            int fullCols = Math.max(2, Math.round(exact - 0.28f));
            int cardW = Math.round((usableW - fullCols * hGap) / (fullCols + 0.28f));
            int minW = Math.round(cardH * 1.45f);
            int maxW = Math.round(cardH * 1.95f);
            if (cardW < minW && fullCols > 2) {
                fullCols--;
                cardW = Math.round((usableW - fullCols * hGap) / (fullCols + 0.28f));
            } else if (cardW > maxW) {
                fullCols++;
                cardW = Math.round((usableW - fullCols * hGap) / (fullCols + 0.28f));
            }
            cardW = Math.max(minW, Math.min(maxW, cardW));
            int totalH = rows * cardH + (rows - 1) * vGap + 2 * vPad;
            int totalW = cols == 0 ? availW
                    : Math.max(availW, 2 * hPad + cols * cardW + Math.max(0, cols - 1) * hGap);
            int nextColX = hPad + fullCols * (cardW + hGap);
            int peekPx = cols > fullCols ? Math.max(0, availW - nextColX) : 0;
            return new GridMetrics(rows, cols, cardW, cardH, hPad, vPad, hGap, vGap, totalW, totalH, fullCols, peekPx);
        }
    }

    static final class Shot {
        final File pack;
        final String entry;
        Shot(File pack, String entry) { this.pack = pack; this.entry = entry; }
    }

    static final class TierArena {
        final String map;
        final String title;
        final int num;
        final int tier;
        final String special;

        TierArena(String map, String title, int num, int tier, String special) {
            this.map = map;
            this.title = title;
            this.num = num;
            this.tier = tier;
            this.special = special;
        }
    }

    static final class TierProgress {
        static final String SCORE_KEYS =
                "g_spScores1\ng_spScores2\ng_spScores3\ng_spScores4\ng_spScores5\ng_spSkill\n";
        private final String[] scores = new String[5];
        final int skill;

        TierProgress(String snapshot) {
            String[] lines = snapshot == null ? new String[0] : snapshot.split("\n", -1);
            for (int i = 0; i < 5; i++)
                scores[i] = i < lines.length ? lines[i] : "";
            int parsed = 2;
            if (lines.length > 5 && !lines[5].trim().isEmpty()) {
                try {
                    parsed = Math.max(1, Math.min(5, Math.round(Float.parseFloat(lines[5].trim()))));
                } catch (NumberFormatException ignored) {
                    parsed = 2;
                }
            }
            skill = parsed;
        }

        private static int parseInfoInt(String info, String key) {
            if (info == null || info.isEmpty()) return 0;
            String[] tokens = info.split("\\\\");
            for (int i = 1; i + 1 < tokens.length; i += 2) {
                if (key.equalsIgnoreCase(tokens[i])) {
                    try {
                        return Integer.parseInt(tokens[i + 1]);
                    } catch (NumberFormatException ignored) {
                        return 0;
                    }
                }
            }
            return 0;
        }

        int bestRank(int level) {
            int best = 0;
            String key = "l" + level;
            for (int n = 0; n < 5; n++) {
                int rank = parseInfoInt(scores[n], key);
                if (rank < 1 || rank > 8) continue;
                if (best == 0 || rank <= best) best = rank;
            }
            return best;
        }

        int bestSkill(int level) {
            int best = 0, bestSk = 0;
            String key = "l" + level;
            for (int n = 0; n < 5; n++) {
                int rank = parseInfoInt(scores[n], key);
                if (rank < 1 || rank > 8) continue;
                if (best == 0 || rank <= best) {
                    best = rank;
                    bestSk = n + 1;
                }
            }
            return bestSk;
        }

        int unlockedTier(List<TierArena> arenas) {
            int maxRegularTier = -1;
            for (TierArena a : arenas) {
                if ("training".equals(a.special)) {
                    if (bestRank(a.num) != 1) return -1;
                } else if (a.special.isEmpty()) {
                    if (a.tier > maxRegularTier) maxRegularTier = a.tier;
                }
            }
            for (int t = 0; t <= maxRegularTier; t++) {
                for (TierArena a : arenas) {
                    if (a.special.isEmpty() && a.tier == t && bestRank(a.num) != 1)
                        return t;
                }
            }
            return maxRegularTier + 1;
        }

        boolean isUnlocked(TierArena arena, List<TierArena> arenas) {
            if ("training".equals(arena.special)) return true;
            int unlocked = unlockedTier(arenas);
            if ("final".equals(arena.special)) return arena.tier <= unlocked;
            return arena.tier <= Math.max(0, unlocked);
        }
    }

    private static final class RawSingle {
        final String map, title, special;
        RawSingle(String map, String title, String special) {
            this.map = map;
            this.title = title;
            this.special = special;
        }
    }

    final Map<String, Shot> shots = new TreeMap<>();
    final Map<String, Integer> maps = new TreeMap<>();
    final Map<String, String> titles = new TreeMap<>();
    final Set<String> models = new TreeSet<>();
    final List<TierArena> tiers = new ArrayList<>();
    private final Set<String> levels = new TreeSet<>();
    private final Map<String, RawSingle> rawSingles = new LinkedHashMap<>();

    List<String> shelf(int mode) {
        List<String> result = new ArrayList<>();
        for (String map : maps.keySet())
            if (mode < 0 || supports(map, mode)) result.add(map);
        return result;
    }

    boolean supports(String map, int mode) {
        return (maps.getOrDefault(map, 0) & (1 << mode)) != 0;
    }

    String displayName(String map) {
        String longName = titles.get(map);
        if (longName != null && !longName.trim().isEmpty())
            return longName.replaceAll("\\^[0-9a-zA-Z]", "").trim().toUpperCase(Locale.ROOT);
        return map.toUpperCase(Locale.ROOT);
    }

    private void add(String names, String types) {
        add(names, types, "", "");
    }

    private void add(String names, String types, String longName, String special) {
        int bits = 0;
        for (String token : types.toLowerCase(Locale.ROOT).split("[,\\s]+")) {
            if (token.equals("1v1") || token.equals("tournament")) token = "tourney";
            if (token.equals("tdm")) token = "team";
            if (token.equals("obelisk")) token = "overload";
            for (int i = 0; i < TYPES.length; i++)
                if (TYPES[i].equals(token)) bits |= 1 << i;
        }
        for (String name : names.split(" ")) {
            maps.put(name, maps.getOrDefault(name, 0) | bits);
            if (!longName.isEmpty()) titles.put(name, longName);
            if ((bits & (1 << 2)) != 0 && !rawSingles.containsKey(name))
                rawSingles.put(name, new RawSingle(name, longName, special.toLowerCase(Locale.ROOT)));
        }
    }

    private void parse(String script) {
        Matcher records = RECORD.matcher(script.replaceAll("(?s)/\\*.*?\\*/|//[^\\r\\n]*", " "));
        while (records.find()) {
            Matcher fields = FIELD.matcher(records.group(1));
            String name = "", types = "ffa", longName = "", special = "";
            while (fields.find()) {
                String key = fields.group(1).toLowerCase(Locale.ROOT);
                String value = fields.group(2) == null ? fields.group(3) : fields.group(2);
                if ("map".equals(key)) name = value.toLowerCase(Locale.ROOT);
                else if ("type".equals(key)) types = value;
                else if ("longname".equals(key)) longName = value;
                else if ("special".equals(key)) special = value;
            }
            if (name.matches("[a-z0-9_+-]{1,54}")) add(name, types, longName, special);
        }
    }

    private void scan(File pack) throws IOException {
        List<String> arenaScripts = new ArrayList<>();
        String arenasTxt = null;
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
                    String content = new String(data, StandardCharsets.UTF_8);
                    if (path.equals("scripts/arenas.txt")) arenasTxt = content;
                    else arenaScripts.add(content);
                }
            }
        }
        // Match ui_gameinfo.c: parse scripts/arenas.txt first, then *.arena files.
        if (arenasTxt != null) parse(arenasTxt);
        for (String script : arenaScripts) parse(script);
    }

    private void buildTiers() {
        tiers.clear();
        List<RawSingle> regular = new ArrayList<>();
        List<RawSingle> specials = new ArrayList<>();
        for (RawSingle raw : rawSingles.values()) {
            if (!maps.containsKey(raw.map)) continue;
            if (raw.special.isEmpty()) regular.add(raw);
            else specials.add(raw);
        }
        int usable = regular.size() >= ARENAS_PER_TIER
                ? regular.size() - (regular.size() % ARENAS_PER_TIER)
                : regular.size();
        int regularTierCount = (usable + ARENAS_PER_TIER - 1) / ARENAS_PER_TIER;
        for (int i = 0; i < usable; i++) {
            RawSingle raw = regular.get(i);
            tiers.add(new TierArena(raw.map, displayName(raw.map), i, i / ARENAS_PER_TIER, ""));
        }
        int specialNum = usable;
        for (RawSingle raw : specials) {
            int tier = "training".equals(raw.special) ? -1 : regularTierCount;
            tiers.add(new TierArena(raw.map, displayName(raw.map), specialNum++, tier, raw.special));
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
        catalog.buildTiers();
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
