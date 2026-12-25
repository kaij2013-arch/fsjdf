package ga;

import java.util.*;
import java.util.function.*;

/** 50 mini games. Plain Java, no Minecraft code. */
public final class Games {
    /** instant != null: first matching message wins. Otherwise end picks a winner when time is up. */
    public record Round(String prompt, Predicate<String> instant, String valid,
                        Function<Map<String, String>, String> end, String reveal) {}
    public record Game(String name, int seconds, Supplier<Round> make) {}

    static final Random R = new Random();
    public static final List<Game> ALL = new ArrayList<>();
    static final String[] WORDS = {"diamond", "netherite", "elytra", "creeper", "villager", "spawner",
        "beacon", "shulker", "trident", "enderman", "obsidian", "emerald", "pickaxe", "totem"};

    static int n(int lo, int hi) { return lo + R.nextInt(hi - lo + 1); }
    static String any(String... a) { return a[R.nextInt(a.length)]; }
    static String word() { return any(WORDS); }
    static String reverse(String s) { return new StringBuilder(s).reverse().toString(); }
    static String code(int len) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < len; i++) b.append("abcdefghjkmnpqrstuvwxyz23456789".charAt(R.nextInt(31)));
        return b.toString();
    }
    static String sorted(String s) { char[] c = s.toCharArray(); Arrays.sort(c); return new String(c); }
    static String shuffle(String s) {
        List<String> l = new ArrayList<>(List.of(s.split("")));
        String out;
        do { Collections.shuffle(l); out = String.join("", l); } while (out.equals(s));
        return out;
    }

    // ---- winner pickers ----
    static String random(List<String> users) { return users.isEmpty() ? null : users.get(R.nextInt(users.size())); }
    static String among(Map<String, String> a, Predicate<String> ok) {
        return random(a.keySet().stream().filter(u -> ok.test(a.get(u).toLowerCase())).toList());
    }
    static String closest(Map<String, String> a, double target) {
        return a.keySet().stream()
            .min(Comparator.comparingDouble(u -> Math.abs(Integer.parseInt(a.get(u)) - target))).orElse(null);
    }
    static double average(Map<String, String> a) {
        return a.values().stream().mapToInt(Integer::parseInt).average().orElse(0);
    }
    static String unique(Map<String, String> a, boolean highest) {
        TreeMap<Integer, List<String>> t = new TreeMap<>();
        a.forEach((u, v) -> t.computeIfAbsent(Integer.parseInt(v), k -> new ArrayList<>()).add(u));
        for (var users : (highest ? t.descendingMap() : t).values())
            if (users.size() == 1) return users.get(0);
        return null;
    }
    static String best(Map<String, String> a, ToIntFunction<String> score) {
        return a.keySet().stream().max(Comparator.comparingInt(u -> score.applyAsInt(a.get(u).toLowerCase()))).orElse(null);
    }
    static String side(Map<String, String> a, boolean majority) {
        long yes = a.values().stream().filter(v -> v.equalsIgnoreCase("yes")).count();
        long no = a.size() - yes;
        if (yes == no) return random(new ArrayList<>(a.keySet()));
        String want = (yes > no) == majority ? "yes" : "no";
        return among(a, want::equals);
    }

    // ---- builders ----
    static void quiz(String name, Supplier<String[]> qa) {
        ALL.add(new Game(name, 45, () -> {
            String[] q = qa.get();
            return new Round(q[0], m -> m.equalsIgnoreCase(q[1]), null, null, q[1]);
        }));
    }
    static void timed(String name, Supplier<Round> r) { ALL.add(new Game(name, 30, r)); }
    static Round vote(String prompt, String valid, Function<Map<String, String>, String> end, String reveal) {
        return new Round(prompt, null, valid, end, reveal);
    }
    static Round guess(String prompt, String valid, String answer) {
        return vote(prompt + " (random correct guess wins)", valid, a -> among(a, answer::equals), answer);
    }
    static String[] qa(String q, Object a) { return new String[]{q, String.valueOf(a)}; }
    static String[] oneOf(String... pairs) { return any(pairs).split("\\|"); }

    static {
        quiz("Type Race", () -> { String c = code(8); return qa("Type: " + c, c); });
        quiz("Reverse It", () -> { String w = word(); return qa("Un-reverse: " + reverse(w), w); });
        quiz("Unscramble", () -> { String w = word(); return qa("Unscramble: " + shuffle(w), w); });
        quiz("Missing Letter", () -> { String w = word(); int i = R.nextInt(w.length());
            return qa("Type the full word: " + w.substring(0, i) + "_" + w.substring(i + 1), w); });
        quiz("No Vowels", () -> { String w = word(); return qa("Add the vowels: " + w.replaceAll("[aeiou]", ""), w); });
        quiz("Secret Code", () -> { String w = word(); StringBuilder b = new StringBuilder();
            for (char c : w.toCharArray()) b.append((char) ('a' + (c - 'a' + 1) % 26));
            return qa("Shift each letter back by 1: " + b, w); });
        quiz("ABC Order", () -> { String w = word(); return qa("Put the letters of '" + w + "' in ABC order", sorted(w)); });
        quiz("Say It Backwards", () -> { String w = word(); return qa("Type backwards: " + w, reverse(w)); });
        quiz("Addition", () -> { int a = n(100, 999), b = n(100, 999); return qa(a + " + " + b, a + b); });
        quiz("Subtraction", () -> { int a = n(500, 999), b = n(100, 499); return qa(a + " - " + b, a - b); });
        quiz("Multiplication", () -> { int a = n(6, 19), b = n(6, 19); return qa(a + " x " + b, a * b); });
        quiz("Division", () -> { int a = n(4, 15), b = n(4, 15); return qa(a * b + " / " + a, b); });
        quiz("Order of Ops", () -> { int a = n(2, 20), b = n(2, 9), c = n(2, 9); return qa(a + " + " + b + " x " + c, a + b * c); });
        quiz("Next Number", () -> { int a = n(1, 20), d = n(3, 12);
            return qa("Next: " + a + ", " + (a + d) + ", " + (a + 2 * d) + ", ?", a + 3 * d); });
        quiz("Letter Count", () -> { String s = code(4).replaceAll(".", "$0x") + "x".repeat(n(0, 4));
            return qa("How many x in " + shuffle(s) + " ?", s.chars().filter(c -> c == 'x').count()); });
        quiz("Odd One Out", () -> oneOf("zombie, skeleton, cow, creeper|cow", "iron, gold, oak, copper|oak",
            "apple, bread, carrot, flint|flint", "boat, minecart, elytra, bucket|bucket"));
        quiz("MC Trivia", () -> oneOf("Which dimension has ghasts?|nether", "What do you tame with bones?|wolf",
            "Boss that lives in the End?|ender dragon", "Which block do you need for a nether portal?|obsidian"));
        quiz("Crafting Riddle", () -> oneOf("3 wheat in a row makes?|bread", "3 sugar cane in a row makes?|paper",
            "8 planks in a ring makes?|chest", "3 wool over 3 planks makes?|bed"));
        quiz("Guess The Mob", () -> oneOf("I hiss then explode|creeper", "Don't look me in the eyes|enderman",
            "I drop gunpowder and cry in the sky|ghast", "I say hmm and trade|villager"));
        quiz("Roman Numerals", () -> oneOf("XIV|14", "XLII|42", "XCIX|99", "LXVII|67", "XXIX|29"));
        quiz("Binary", () -> { int a = n(8, 63); return qa("Binary to number: " + Integer.toBinaryString(a), a); });
        quiz("Hidden Number", () -> qa("Guess my number, 1-20", n(1, 20)));
        quiz("Initials", () -> { String a = word(), b = word(), c = word(), d = word();
            return qa("First letters of: " + String.join(" ", a, b, c, d), "" + a.charAt(0) + b.charAt(0) + c.charAt(0) + d.charAt(0)); });
        quiz("Nth Letter", () -> { String w = word(); int i = n(1, w.length());
            return qa("Letter number " + i + " of " + w + "?", w.charAt(i - 1)); });
        quiz("Longest Word", () -> oneOf("cow, piglin, bat|piglin", "tnt, lava, shulker|shulker", "ice, beacon, dirt|beacon"));
        quiz("Biggest Number", () -> { List<Integer> l = R.ints(5, 1000, 9999).boxed().toList();
            return qa("Biggest of " + l, Collections.max(l)); });
        quiz("Digit Sum", () -> { int a = n(10000, 99999);
            return qa("Add the digits of " + a, String.valueOf(a).chars().map(c -> c - '0').sum()); });
        quiz("Missing Number", () -> { List<Integer> l = new ArrayList<>(List.of(1, 2, 3, 4, 5, 6, 7, 8, 9));
            Collections.shuffle(l); int gone = l.remove(0); return qa("Which of 1-9 is missing? " + l, gone); });
        ALL.add(new Game("Exact Caps", 45, () -> { StringBuilder b = new StringBuilder();
            for (char c : word().toCharArray()) b.append(R.nextBoolean() ? Character.toUpperCase(c) : c);
            String s = b.toString(); return new Round("Match the capitals: " + s, s::equals, null, null, s); }));
        quiz("Double Letter", () -> oneOf("stone, apple, sword|apple", "torch, melon, arrow|arrow", "wheat, sheep, bread|sheep"));

        String num = "\\d{1,4}";
        timed("Closest Number", () -> { int t = n(1, 1000);
            return vote("Closest to my number (1-1000)", num, a -> closest(a, t), "" + t); });
        timed("Two Thirds", () -> vote("Pick 0-100. Closest to 2/3 of the average wins", "\\d{1,2}|100",
            a -> closest(a, average(a) * 2 / 3), "2/3 of average"));
        timed("Lowest Unique", () -> vote("Lowest number nobody else picks", num, a -> unique(a, false), "lowest unique"));
        timed("Highest Unique", () -> vote("Highest number (1-50) nobody else picks", "[1-9]|[1-4]\\d|50",
            a -> unique(a, true), "highest unique"));
        timed("Raffle", () -> vote("Type: ticket", "(?i)ticket", a -> among(a, v -> true), "random ticket"));
        timed("Coin Flip", () -> guess("heads or tails?", "(?i)heads|tails", any("heads", "tails")));
        timed("Dice Roll", () -> guess("Roll: 1-6", "[1-6]", "" + n(1, 6)));
        timed("Rock Paper Scissors", () -> { String mine = any("rock", "paper", "scissors");
            String beats = mine.equals("rock") ? "paper" : mine.equals("paper") ? "scissors" : "rock";
            return vote("Beat me: rock, paper or scissors", "(?i)rock|paper|scissors", a -> among(a, beats::equals), "I threw " + mine); });
        timed("Lucky Color", () -> guess("red, blue, green or yellow?", "(?i)red|blue|green|yellow", any("red", "blue", "green", "yellow")));
        timed("High Low", () -> guess("Card is 1-13. Is it high (8+) or low?", "(?i)high|low", n(1, 13) >= 8 ? "high" : "low"));
        timed("Minority", () -> vote("yes or no? Smaller side wins", "(?i)yes|no", a -> side(a, false), "minority"));
        timed("Majority", () -> vote("yes or no? Bigger side wins", "(?i)yes|no", a -> side(a, true), "majority"));
        timed("Big Word", () -> { String l = any("b", "c", "s", "t");
            return vote("Longest word starting with " + l + " (honour system)", "(?i)" + l + "[a-z]{2,19}", a -> best(a, String::length), "longest"); });
        timed("Tiny Word", () -> { String l = any("b", "c", "s", "t");
            return vote("Shortest 3+ letter word starting with " + l, "(?i)" + l + "[a-z]{2,19}", a -> best(a, w -> -w.length()), "shortest"); });
        timed("Vowel Hunter", () -> vote("Type one word with the most vowels", "(?i)[a-z]{2,20}",
            a -> best(a, w -> w.replaceAll("[^aeiou]", "").length()), "most vowels"));
        timed("Cup Shuffle", () -> guess("Which cup has the diamond? 1-3", "[1-3]", "" + n(1, 3)));
        timed("Horse Race", () -> guess("Back a horse: 1-4", "[1-4]", "" + n(1, 4)));
        timed("Average Joe", () -> vote("Pick 1-100. Closest to the average wins", "[1-9]\\d?|100",
            a -> closest(a, average(a)), "the average"));
        timed("Minefield", () -> { String bomb = "" + n(1, 9);
            return vote("Step on a tile 1-9. Avoid the TNT!", "[1-9]", a -> among(a, v -> !v.equals(bomb)), "TNT was on " + bomb); });
        timed("Roulette", () -> { int s = n(0, 14);
            return guess("red, black or green?", "(?i)red|black|green", s == 0 ? "green" : s % 2 == 0 ? "black" : "red"); });
    }
}
