package com.agrocast.repository;

import com.agrocast.model.Parcel;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ParcelRepository extends JpaRepository<Parcel, Long> {
    List<Parcel> findByStatus(String status);
    List<Parcel> findByStatusNot(String status);
    List<Parcel> findAllByOrderByPlantingDateAsc();
}
