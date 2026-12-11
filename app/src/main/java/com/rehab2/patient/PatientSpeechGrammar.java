package com.rehab2.patient;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** First-person agreement only. Guide questions address the patient, not the guide's voice. */
public final class PatientSpeechGrammar {
    private PatientSpeechGrammar() {}
    private static final class Rule {
        final Pattern pattern;
        final String replacement;
        Rule(String from, String to) {
            pattern = Pattern.compile("(?iu)(?<![\\p{L}])" + Pattern.quote(from) + "(?![\\p{L}])");
            replacement = to;
        }
    }
    private static Rule[] compile(String[][] pairs) {
        Rule[] rules = new Rule[pairs.length];
        for (int i=0;i<pairs.length;i++) rules[i] = new Rule(pairs[i][0], pairs[i][1]);
        return rules;
    }
    // Lazy immutable language tables: ICU Unicode-boundary compilation is expensive
    // on Android. Matchers stay local to each invocation and cannot leak across users.
    private static final class Slovenian {
        static final Rule[] RULES = compile(new String[][] {
                {"rada bi počivala", "rad bi počival"}, {"rada bi povedala", "rad bi povedal"},
                {"rada bi poslušala", "rad bi poslušal"}, {"rada bi gledala", "rad bi gledal"},
                {"rada bi govorila", "rad bi govoril"}, {"rada bi poslala", "rad bi poslal"},
                {"rada bi videla", "rad bi videl"}, {"rada bi kadila", "rad bi kadil"},
                {"rada bi jedla", "rad bi jedel"}, {"rada bi pila", "rad bi pil"},
                {"rada bi šla", "rad bi šel"}, {"rada te imam", "rad te imam"},
                {"rada imam", "rad imam"}, {"rada bi", "rad bi"},
                {"sama bom izbrala", "sam bom izbral"}, {"sama izbrala", "sam izbral"},
                {"sama bom", "sam bom"},
                {"utrujena sem", "utrujen sem"}, {"lačna sem", "lačen sem"},
                {"žejna sem", "žejen sem"}, {"zaspana sem", "zaspan sem"},
                {"vesela sem", "vesel sem"}, {"žalostna sem", "žalosten sem"},
                {"prebolela sem", "prebolel sem"}, {"rojena sem", "rojen sem"},
                {"stara sem", "star sem"}, {"kaj bi jedla", "kaj bi jedel"},
                {"pokazala ti bom", "pokazal ti bom"}, {"nisem končala", "nisem končal"},
                {"nisem žejna", "nisem žejen"}, {"nisem lačna", "nisem lačen"},
                {"jezna sem", "jezen sem"}, {"opazila sem", "opazil sem"},
                {"da bom padla", "da bom padel"},
                {"bi rada jedla", "bi rad jedel"}, {"kaj bi delala", "kaj bi delal"},
                {"bi rada", "bi rad"}, {"si lačna", "si lačen"},
                {"si žejna", "si žejen"}, {"si utrujena", "si utrujen"}, {"si zaspana", "si zaspan"}
            });
    }
    private static final class Ukrainian {
        static final Rule[] RULES = compile(new String[][] {
                {"я хотіла б", "я хотів би"}, {"я втомилася", "я втомився"},
                {"я втомлена", "я втомлений"}, {"я голодна", "я голодний"},
                {"я перенесла", "я переніс"}, {"я народилася", "я народився"},
                {"я сама", "я сам"}, {"я не закінчила", "я не закінчив"},
                {"я не голодна", "я не голодний"}, {"я помітила", "я помітив"},
                {"ти хотіла б", "ти хотів би"}
            });
    }
    public static String resolve(String text, String language, boolean male) {
        if (!male || text == null) return text;
        final Rule[] rules;
        if ("sl".equals(language)) rules = Slovenian.RULES;
        else if ("uk".equals(language) || "ua".equals(language)) rules = Ukrainian.RULES;
        else return text;
        String result = text;
        for (Rule rule : rules) {
            Matcher matcher = rule.pattern.matcher(result);
            if (!matcher.find()) continue;
            StringBuffer out = new StringBuffer();
            do {
                String original = matcher.group(), replacement = rule.replacement;
                if (original.equals(original.toUpperCase(Locale.ROOT))) replacement = replacement.toUpperCase(Locale.ROOT);
                else if (Character.isUpperCase(original.charAt(0))) replacement = Character.toUpperCase(replacement.charAt(0)) + replacement.substring(1);
                matcher.appendReplacement(out, Matcher.quoteReplacement(replacement));
            } while (matcher.find());
            matcher.appendTail(out);
            result = out.toString();
        }
        return result;
    }
    public static String voice(boolean patientMale, boolean guide) {
        return patientMale != guide ? "onyx" : "coral";
    }
}
