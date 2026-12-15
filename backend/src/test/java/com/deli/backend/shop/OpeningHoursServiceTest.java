package com.deli.backend.shop;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.deli.backend.common.exceptions.ValidationException;
import com.deli.backend.shop.dtos.OpeningHoursDayRequest;
import com.deli.backend.shop.dtos.UpdateOpeningHoursRequest;
import com.deli.backend.shop.entities.OpeningHours;
import com.deli.backend.siterebuild.SiteChanges;

@ExtendWith(MockitoExtension.class)
class OpeningHoursServiceTest {

    @Mock
    private SiteChanges siteChanges;
    @Mock
    private OpeningHoursRepository repo;

    @InjectMocks
    private OpeningHoursService service;

    private static List<OpeningHoursDayRequest> week() {
        return new ArrayList<>(Arrays.stream(DayOfWeek.values())
                .map(day -> day == DayOfWeek.SUNDAY
                        ? new OpeningHoursDayRequest(day.name(), null, null)
                        : new OpeningHoursDayRequest(day.name(), "09:00", "17:30"))
                .toList());
    }

    @SuppressWarnings("unchecked")
    private Collection<OpeningHours> saved() {
        ArgumentCaptor<Collection<OpeningHours>> captor = ArgumentCaptor.forClass(Collection.class);
        verify(repo).saveAllAndFlush(captor.capture());
        return captor.getValue();
    }

    @Test
    void replace_nothingSavedYet_createsAllSevenDays() {
        when(repo.findAll()).thenReturn(List.of());

        service.replace(new UpdateOpeningHoursRequest(week()));

        Collection<OpeningHours> saved = saved();
        assertThat(saved).hasSize(7);
        OpeningHours monday = saved.stream().filter(d -> d.getDay() == DayOfWeek.MONDAY).findFirst().orElseThrow();
        assertThat(monday.getOpensAt()).isEqualTo(LocalTime.of(9, 0));
        assertThat(monday.getClosesAt()).isEqualTo(LocalTime.of(17, 30));
        assertThat(saved.stream().filter(d -> d.getDay() == DayOfWeek.SUNDAY).findFirst().orElseThrow().isClosed())
                .isTrue();
        verify(siteChanges).changed(SiteChanges.OPENING_HOURS);
    }

    @Test
    void replace_existingWeek_updatesTheSameRows() {
        List<OpeningHours> existing = Arrays.stream(DayOfWeek.values()).map(OpeningHours::new).toList();
        when(repo.findAll()).thenReturn(existing);

        service.replace(new UpdateOpeningHoursRequest(week()));

        assertThat(saved()).containsExactlyInAnyOrderElementsOf(existing);
        assertThat(existing.get(0).getOpensAt()).isEqualTo(LocalTime.of(9, 0));
    }

    @Test
    void replace_sixDays_throwsValidationOnDaysAndSavesNothing() {
        List<OpeningHoursDayRequest> days = week();
        days.remove(6);

        assertThatThrownBy(() -> service.replace(new UpdateOpeningHoursRequest(days)))
                .isInstanceOf(ValidationException.class)
                .satisfies(e -> assertThat(((ValidationException) e).getErrors())
                        .containsEntry("days", List.of(OpeningHoursService.EVERY_DAY_ONCE)));
        verify(repo, never()).saveAllAndFlush(any());
        verify(siteChanges, never()).changed(any());
    }

    @Test
    void replace_sevenEntriesWithADuplicate_throwsValidation() {
        List<OpeningHoursDayRequest> days = week();
        days.set(6, new OpeningHoursDayRequest("MONDAY", null, null));

        assertThatThrownBy(() -> service.replace(new UpdateOpeningHoursRequest(days)))
                .isInstanceOf(ValidationException.class);
        verify(repo, never()).saveAllAndFlush(any());
    }

    @Test
    void replace_eightEntries_throwsValidation() {
        List<OpeningHoursDayRequest> days = week();
        days.add(new OpeningHoursDayRequest("MONDAY", null, null));

        assertThatThrownBy(() -> service.replace(new UpdateOpeningHoursRequest(days)))
                .isInstanceOf(ValidationException.class);
    }

    @Test
    void week_nothingSaved_isTheShopsStandardWeek() {
        when(repo.findAllByOrderByDayOfWeekAsc()).thenReturn(List.of());

        List<OpeningHours> week = service.week();

        assertThat(week).extracting(OpeningHours::getDay).containsExactly(DayOfWeek.values());
        assertThat(week).extracting(OpeningHours::getOpensAt).containsExactly(
                null, null, LocalTime.of(9, 0), LocalTime.of(9, 0), LocalTime.of(9, 0),
                LocalTime.of(9, 0), null);
        assertThat(week).extracting(OpeningHours::getClosesAt).containsExactly(
                null, null, LocalTime.of(18, 0), LocalTime.of(18, 0), LocalTime.of(18, 0),
                LocalTime.of(13, 0), null);
    }

    @Test
    void week_saved_isWhatWasSaved() {
        OpeningHours monday = new OpeningHours(DayOfWeek.MONDAY);
        when(repo.findAllByOrderByDayOfWeekAsc()).thenReturn(List.of(monday));

        assertThat(service.week()).containsExactly(monday);
    }
}
