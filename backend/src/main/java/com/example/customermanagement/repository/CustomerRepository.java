package com.example.customermanagement.repository;

import com.example.customermanagement.model.Customer;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface CustomerRepository extends JpaRepository<Customer, Long> {

    Optional<Customer> findByNicNumber(String nicNumber);

    boolean existsByNicNumber(String nicNumber);

    boolean existsByNicNumberAndIdNot(String nicNumber, Long id);

    @EntityGraph(attributePaths = {"mobileNumbers", "addresses", "addresses.city", "addresses.country", "familyMembers"})
    @Query("select c from Customer c where c.id = :id")
    Optional<Customer> findDetailedById(@Param("id") Long id);

    @Query("select c from Customer c where " +
            "(:search is null or trim(:search) = '' or lower(c.name) like lower(concat('%', :search, '%')) or lower(c.nicNumber) like lower(concat('%', :search, '%')))")
    Page<Customer> search(@Param("search") String search, Pageable pageable);

    @Query("select c from Customer c where c.nicNumber in :nics")
    List<Customer> findByNicNumberIn(@Param("nics") Collection<String> nics);
}
