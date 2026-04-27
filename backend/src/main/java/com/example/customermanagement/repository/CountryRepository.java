package com.example.customermanagement.repository;

import com.example.customermanagement.model.Country;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;

public interface CountryRepository extends JpaRepository<Country, Long> {

    @Query("select c from Country c where lower(c.name) in :names")
    List<Country> findByNormalizedNames(@Param("names") Collection<String> names);
}
