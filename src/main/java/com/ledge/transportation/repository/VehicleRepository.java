package com.ledge.transportation.repository;

import com.ledge.transportation.domain.Vehicle;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface VehicleRepository extends JpaRepository<Vehicle, Long> {
    List<Vehicle> findByCompanyIdAndActiveTrueOrderByVehicleNumberAsc(Long companyId);
    Optional<Vehicle> findByIdAndCompanyId(Long id, Long companyId);
}
