package com.example.customermanagement.repository;

import com.example.customermanagement.model.City;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface CityRepository extends JpaRepository<City, Long> {

    @Query("select c from City c where lower(c.name) in :names")
    List<City> findByNormalizedNames(@Param("names") Collection<String> names);
}
