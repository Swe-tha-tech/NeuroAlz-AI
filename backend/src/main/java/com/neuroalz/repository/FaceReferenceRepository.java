package com.neuroalz.repository;

import com.neuroalz.entity.FaceReference;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface FaceReferenceRepository extends JpaRepository<FaceReference, Long> {
    Optional<FaceReference> findByPersonId(Long personId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("DELETE FROM FaceReference f WHERE f.person.id = :personId")
    void deleteByPersonId(@Param("personId") Long personId);
}
