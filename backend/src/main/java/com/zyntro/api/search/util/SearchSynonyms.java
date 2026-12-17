package com.zyntro.api.search.util;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Bilingual EN/AR electronics synonym catalog seeded into Typesense during collection creation/reindex. */
public final class SearchSynonyms {

    public record SynonymEntry(String id, List<String> synonyms) {
    }

    private static final List<SynonymEntry> ENTRIES = buildEntries();

    private SearchSynonyms() {
    }

    public static List<SynonymEntry> all() {
        return ENTRIES;
    }

    public static Map<String, List<String>> asNormalizedMap() {
        Map<String, List<String>> map = new LinkedHashMap<>();
        for (SynonymEntry entry : ENTRIES) {
            map.put(entry.id(), entry.synonyms());
        }
        return map;
    }

    private static List<SynonymEntry> buildEntries() {
        return List.of(
                entry("syn-iphone", "iphone", "ايفون", "آيفون", "اي فون"),
                entry("syn-samsung", "samsung", "سامسونج", "سامسونغ"),
                entry("syn-galaxy", "galaxy", "جالاكسي", "جلاكسي"),
                entry("syn-apple", "apple", "ابل", "أبل"),
                entry("syn-macbook", "macbook", "ماك بوك", "ماكبوك"),
                entry("syn-smartphone", "smartphone", "phone", "mobile", "موبايل", "هاتف", "تليفون", "جوال"),
                entry("syn-smartwatch", "smartwatch", "watch", "ساعة ذكية", "ساعة", "ساعات ذكية"),
                entry("syn-laptop", "laptop", "notebook", "ultrabook", "لابتوب", "لاب توب", "كمبيوتر محمول"),
                entry("syn-tv", "tv", "television", "smart tv", "تلفزيون", "تليفزيون", "شاشة", "شاشات"),
                entry("syn-fridge", "fridge", "refrigerator", "ثلاجة", "ثلاجات", "ديب فريزر"),
                entry("syn-microwave", "microwave", "oven", "ميكروويف", "مايكرويف", "فرن"),
                entry("syn-earbuds", "earbuds", "headphones", "headset", "tws", "سماعات", "سماعة", "سماعات لاسلكية"),
                entry("syn-airpods", "airpods", "ايربودز", "إيربودز"),
                entry("syn-speaker", "speaker", "soundbar", "سبيكر", "مكبر صوت", "ساوند بار"),
                entry("syn-ps5", "ps5", "playstation 5", "playstation", "بلايستيشن 5", "بلاي ستيشن 5", "بلايستيشن"),
                entry("syn-xbox", "xbox", "اكس بوكس", "إكس بوكس"),
                entry("syn-nintendo", "nintendo", "switch", "نينتندو", "نينتندو سويتش"),
                entry("syn-controller", "controller", "gamepad", "dualsense", "ذراع تحكم", "دراع"),
                entry("syn-xiaomi", "xiaomi", "redmi", "شاومي", "ريدمي"),
                entry("syn-sony", "sony", "سوني"),
                entry("syn-lg", "lg", "ال جي", "إل جي"),
                entry("syn-asus", "asus", "rog", "اسوس", "أسوس"),
                entry("syn-hp", "hp", "إتش بي", "اتش بي"),
                entry("syn-bosch", "bosch", "بوش"),
                entry("syn-tornado", "tornado", "تورنيدو"),
                entry("syn-sonos", "sonos", "سونوس"),
                entry("syn-anc", "anc", "noise cancelling", "عزل الضوضاء", "عزل ضوضاء")
        );
    }

    private static SynonymEntry entry(String id, String... rawTerms) {
        Set<String> normalized = new LinkedHashSet<>();
        for (String term : rawTerms) {
            String norm = SearchTextNormalizer.normalizeDocumentText(term);
            if (!norm.isEmpty()) {
                normalized.add(norm);
            }
        }
        return new SynonymEntry(id, List.copyOf(normalized));
    }
}
