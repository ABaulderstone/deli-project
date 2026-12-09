package com.deli.backend.shop;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.deli.backend.shop.entities.OpeningHours;

public interface OpeningHoursRepository extends JpaRepository<OpeningHours, Short> {

    /** Monday first. Empty until staff first save the hours. */
    List<OpeningHours> findAllByOrderByDayOfWeekAsc();
}
