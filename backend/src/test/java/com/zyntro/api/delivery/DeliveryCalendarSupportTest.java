package com.zyntro.api.delivery;

import com.zyntro.api.delivery.service.DeliveryCalendarSupport;
import com.zyntro.api.delivery.service.DeliveryCalendarSupport.EtaWindow;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

class DeliveryCalendarSupportTest {

    @Test
    void beforeCairoCutoffDispatchesSameDay() {
        // 2026-12-21 is Monday; 13:30 UTC == 15:30 Africa/Cairo (EET UTC+2)
        Clock clock = Clock.fixed(Instant.parse("2026-12-21T13:30:00Z"), DeliveryCalendarSupport.CAIRO_ZONE);

        EtaWindow eta = DeliveryCalendarSupport.computeEtaWindow(clock, 1, 2, false);

        assertThat(eta.ordersBeforeCutoff()).isTrue();
        assertThat(eta.dispatchDate()).isEqualTo(LocalDate.of(2026, 12, 21));
        assertThat(eta.earliestDate()).isEqualTo(LocalDate.of(2026, 12, 22));
        assertThat(eta.latestDate()).isEqualTo(LocalDate.of(2026, 12, 23));
        assertThat(eta.formattedWindow()).isEqualTo("Tue, Dec 22 – Wed, Dec 23");
    }

    @Test
    void atOrAfterCairoCutoffRollsToNextBusinessDay() {
        // 2026-12-21 14:00 UTC == 16:00 Africa/Cairo (EET UTC+2)
        Clock clock = Clock.fixed(Instant.parse("2026-12-21T14:00:00Z"), DeliveryCalendarSupport.CAIRO_ZONE);

        EtaWindow eta = DeliveryCalendarSupport.computeEtaWindow(clock, 1, 2, false);

        assertThat(eta.ordersBeforeCutoff()).isFalse();
        assertThat(eta.dispatchDate()).isEqualTo(LocalDate.of(2026, 12, 22));
        assertThat(eta.earliestDate()).isEqualTo(LocalDate.of(2026, 12, 23));
        assertThat(eta.latestDate()).isEqualTo(LocalDate.of(2026, 12, 24));
    }

    @Test
    void fridayDispatchAndTransitDaysAreSkipped() {
        // 2026-12-24 is Thursday; 14:30 UTC == 16:30 Cairo -> skips Friday Dec 25 -> dispatches Sat Dec 26
        Clock thursdayLate = Clock.fixed(Instant.parse("2026-12-24T14:30:00Z"), DeliveryCalendarSupport.CAIRO_ZONE);
        EtaWindow etaLate = DeliveryCalendarSupport.computeEtaWindow(thursdayLate, 1, 2, false);

        assertThat(etaLate.ordersBeforeCutoff()).isFalse();
        assertThat(etaLate.dispatchDate()).isEqualTo(LocalDate.of(2026, 12, 26));
        assertThat(etaLate.earliestDate()).isEqualTo(LocalDate.of(2026, 12, 27));
        assertThat(etaLate.latestDate()).isEqualTo(LocalDate.of(2026, 12, 28));

        // 2026-12-25 is Friday morning -> never dispatches same day
        Clock fridayMorning = Clock.fixed(Instant.parse("2026-12-25T08:00:00Z"), DeliveryCalendarSupport.CAIRO_ZONE);
        EtaWindow etaFriday = DeliveryCalendarSupport.computeEtaWindow(fridayMorning, 1, 1, false);
        assertThat(etaFriday.ordersBeforeCutoff()).isFalse();
        assertThat(etaFriday.dispatchDate()).isEqualTo(LocalDate.of(2026, 12, 26));
        assertThat(etaFriday.earliestDate()).isEqualTo(LocalDate.of(2026, 12, 27));
    }

    @Test
    void arabicWindowUsesWesternDigitsOnly() {
        Clock clock = Clock.fixed(Instant.parse("2026-12-21T10:00:00Z"), DeliveryCalendarSupport.CAIRO_ZONE);

        EtaWindow eta = DeliveryCalendarSupport.computeEtaWindow(clock, 1, 2, true);

        assertThat(eta.formattedWindow()).matches(".*[0-9].*");
        assertThat(eta.formattedWindow()).doesNotMatch(".*[\\u0660-\\u0669\\u06F0-\\u06F9].*");
    }
}
