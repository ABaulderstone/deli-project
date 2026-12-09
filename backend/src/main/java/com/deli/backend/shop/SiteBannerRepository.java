package com.deli.backend.shop;

import org.springframework.data.jpa.repository.JpaRepository;

import com.deli.backend.shop.entities.SiteBanner;

public interface SiteBannerRepository extends JpaRepository<SiteBanner, Short> {
}
