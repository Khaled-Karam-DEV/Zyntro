package com.zyntro.api.delivery.service;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Pure Africa/Cairo business calendar helper for delivery dispatch cutoffs and ETA formatting.
 * Always emits Western/Latin digits (0-9) in both English and Arabic strings.
 */
public final class DeliveryCalendarSupport {

    public static final ZoneId CAIRO_ZONE = ZoneId.of("Africa/Cairo");
    public static final LocalTime DAILY_CUTOFF = LocalTime.of(16, 0);
    public static final String CUTOFF_DISPLAY = "16:00";

    private static final DateTimeFormatter EN_DATE_FORMATTER =
            DateTimeFormatter.ofPattern("EEE, MMM d", Locale.ENGLISH);
    private static final DateTimeFormatter AR_DATE_FORMATTER =
            DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.forLanguageTag("ar-EG-u-nu-latn"));

    private DeliveryCalendarSupport() {
    }

    public record EtaWindow(
            LocalDate dispatchDate,
            LocalDate earliestDate,
            LocalDate latestDate,
            boolean ordersBeforeCutoff,
            String formattedWindow
    ) {
    }

    public static EtaWindow computeEtaWindow(
            Clock clock,
            int minBusinessDays,
            int maxBusinessDays,
            boolean arabic
    ) {
        ZonedDateTime cairoNow = ZonedDateTime.now(clock.withZone(CAIRO_ZONE));
        LocalDate today = cairoNow.toLocalDate();
        boolean isFriday = cairoNow.getDayOfWeek() == DayOfWeek.FRIDAY;
        boolean beforeCutoff = !isFriday && cairoNow.toLocalTime().isBefore(DAILY_CUTOFF);

        LocalDate dispatchDate = beforeCutoff ? today : nextBusinessDay(today);
        LocalDate earliest = addBusinessDays(dispatchDate, Math.max(0, minBusinessDays));
        LocalDate latest = addBusinessDays(dispatchDate, Math.max(Math.max(0, minBusinessDays), maxBusinessDays));

        String formatted = formatWindow(earliest, latest, arabic);
        return new EtaWindow(dispatchDate, earliest, latest, beforeCutoff, formatted);
    }

    public static LocalDate nextBusinessDay(LocalDate date) {
        LocalDate candidate = date.plusDays(1);
        while (candidate.getDayOfWeek() == DayOfWeek.FRIDAY) {
            candidate = candidate.plusDays(1);
        }
        return candidate;
    }

    public static LocalDate addBusinessDays(LocalDate start, int businessDays) {
        LocalDate current = start;
        int remaining = businessDays;
        while (remaining > 0) {
            current = current.plusDays(1);
            if (current.getDayOfWeek() != DayOfWeek.FRIDAY) {
                remaining--;
            }
        }
        return current;
    }

    public static String formatWindow(LocalDate earliest, LocalDate latest, boolean arabic) {
        DateTimeFormatter fmt = arabic ? AR_DATE_FORMATTER : EN_DATE_FORMATTER;
        String startText = forceWesternDigits(earliest.format(fmt));
        if (earliest.equals(latest)) {
            return startText;
        }
        String endText = forceWesternDigits(latest.format(fmt));
        return startText + " – " + endText;
    }

    /** Defensive safeguard ensuring zero Eastern Arabic numerals (٠-٩) ever appear in output. */
    public static String forceWesternDigits(String input) {
        if (input == null || input.isEmpty()) {
            return input;
        }
        StringBuilder out = new StringBuilder(input.length());
        for (int i = 0; i < input.length(); i++) {
            char ch = input.charAt(i);
            if (ch >= '\u0660' && ch <= '\u0669') {
                out.append((char) ('0' + (ch - '\u0660')));
            } else if (ch >= '\u06F0' && ch <= '\u06F9') {
                out.append((char) ('0' + (ch - '\u06F0')));
            } else {
                out.append(ch);
            }
        }
        return out.toString();
    }
}
