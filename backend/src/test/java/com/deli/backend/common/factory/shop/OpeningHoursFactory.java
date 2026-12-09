package com.deli.backend.common.factory.shop;

import java.time.DayOfWeek;
import java.util.Arrays;
import java.util.List;

import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import com.deli.backend.common.factory.BaseFactory;
import com.deli.backend.shop.OpeningHoursRepository;
import com.deli.backend.shop.entities.OpeningHours;
import com.github.javafaker.Faker;

@Component
@Profile("test")
public class OpeningHoursFactory extends BaseFactory {

    private final OpeningHoursRepository repo;

    public OpeningHoursFactory(Faker faker, OpeningHoursRepository repo) {
        super(faker);
        this.repo = repo;
    }

    /** Builds an unsaved day: Monday and closed unless the options say otherwise. */
    public OpeningHours build(OpeningHoursFactoryOptions options) {
        OpeningHours hours = new OpeningHours(options.getDay() != null ? options.getDay() : DayOfWeek.MONDAY);
        hours.setHours(options.getOpensAt(), options.getClosesAt());
        return hours;
    }

    public OpeningHours build() {
        return build(OpeningHoursFactoryOptions.builder().build());
    }

    public OpeningHours create(OpeningHoursFactoryOptions options) {
        return repo.saveAndFlush(build(options));
    }

    public OpeningHours create() {
        return create(OpeningHoursFactoryOptions.builder().build());
    }

    /** A whole saved week: Monday to Saturday 08:00–18:00, Sunday closed. */
    public List<OpeningHours> createWeek() {
        return Arrays.stream(DayOfWeek.values())
                .map(day -> day == DayOfWeek.SUNDAY
                        ? create(OpeningHoursFactoryOptions.builder().day(day).build())
                        : create(OpeningHoursFactoryOptions.builder().day(day).open("08:00", "18:00").build()))
                .toList();
    }

    public OpeningHours find(DayOfWeek day) {
        return repo.findById((short) day.getValue()).orElseThrow();
    }

    @Override
    public boolean repoEmpty() {
        return repo.count() == 0;
    }
}
