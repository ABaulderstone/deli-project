package com.deli.backend.shop;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.deli.backend.common.exceptions.ValidationException;
import com.deli.backend.shop.dtos.OpeningHoursDayRequest;
import com.deli.backend.shop.dtos.UpdateOpeningHoursRequest;
import com.deli.backend.shop.entities.OpeningHours;
import com.deli.backend.siterebuild.SiteChanges;

/** The shop's weekly opening hours: read by the CRM and the public catalog, replaced as a whole week. */
@Service
public class OpeningHoursService {

    static final String EVERY_DAY_ONCE = "must list each day of the week exactly once";

    /**
     * The shop's standard week, as the client gave it (2026-12-09): Wednesday to Friday 9–6, Saturday
     * 9–1, closed Sunday to Tuesday. Days not listed are closed.
     */
    private static final Map<DayOfWeek, LocalTime[]> DEFAULT_WEEK = Map.of(
            DayOfWeek.WEDNESDAY, new LocalTime[] { LocalTime.of(9, 0), LocalTime.of(18, 0) },
            DayOfWeek.THURSDAY, new LocalTime[] { LocalTime.of(9, 0), LocalTime.of(18, 0) },
            DayOfWeek.FRIDAY, new LocalTime[] { LocalTime.of(9, 0), LocalTime.of(18, 0) },
            DayOfWeek.SATURDAY, new LocalTime[] { LocalTime.of(9, 0), LocalTime.of(13, 0) });

    private final OpeningHoursRepository repo;
    private final SiteChanges siteChanges;

    public OpeningHoursService(OpeningHoursRepository repo, SiteChanges siteChanges) {
        this.repo = repo;
        this.siteChanges = siteChanges;
    }

    /**
     * The week, Monday first: what staff saved, or {@link #defaultWeek()} until they first save, so
     * the CRM and the storefront always have seven days to show.
     */
    @Transactional(readOnly = true)
    public List<OpeningHours> week() {
        List<OpeningHours> saved = repo.findAllByOrderByDayOfWeekAsc();
        return saved.isEmpty() ? defaultWeek() : saved;
    }

    /**
     * Monday and Tuesday closed, Wednesday to Friday 09:00–18:00, Saturday 09:00–13:00, Sunday closed.
     * Unsaved entities.
     */
    static List<OpeningHours> defaultWeek() {
        return Arrays.stream(DayOfWeek.values()).map(day -> {
            OpeningHours hours = new OpeningHours(day);
            LocalTime[] range = DEFAULT_WEEK.get(day);
            hours.setHours(range == null ? null : range[0], range == null ? null : range[1]);
            return hours;
        }).toList();
    }

    /**
     * Replaces the whole week. Rows are updated in place (or created the first time), so two saves at
     * once simply end with the later one (last write wins, like the other settings-style edits).
     */
    @Transactional
    public List<OpeningHours> replace(UpdateOpeningHoursRequest data) {
        Set<DayOfWeek> days = data.days().stream().map(day -> DayOfWeek.valueOf(day.day()))
                .collect(Collectors.toCollection(() -> EnumSet.noneOf(DayOfWeek.class)));
        if (data.days().size() != 7 || days.size() != 7) {
            throw new ValidationException(Map.of("days", List.of(EVERY_DAY_ONCE)));
        }

        Map<DayOfWeek, OpeningHours> existing = repo.findAll().stream()
                .collect(Collectors.toMap(OpeningHours::getDay, Function.identity()));
        for (OpeningHoursDayRequest day : data.days()) {
            DayOfWeek dayOfWeek = DayOfWeek.valueOf(day.day());
            OpeningHours hours = existing.computeIfAbsent(dayOfWeek, OpeningHours::new);
            hours.setHours(OpeningTimes.parse(day.opens()), OpeningTimes.parse(day.closes()));
        }
        repo.saveAllAndFlush(existing.values());
        siteChanges.changed(SiteChanges.OPENING_HOURS);
        return repo.findAllByOrderByDayOfWeekAsc();
    }
}
