package com.farmsetu.repository;

import com.farmsetu.entity.Address;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AddressRepository extends JpaRepository<Address, Long> {

    List<Address> findByUserId(Long userId);

    /** Ownership-safe lookup: returns the address only if it belongs to that user. */
    Optional<Address> findByIdAndUserId(Long id, Long userId);
}
