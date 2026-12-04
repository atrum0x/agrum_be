package com.atrum.agrum.sundry;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SundryRecordChangeRepository extends JpaRepository<SundryRecordChange, Long> {

    // JPQL, so the estate filter applies; newest first
    @Query("""
            SELECT c FROM SundryRecordChange c JOIN FETCH c.changedBy
            WHERE c.sundryId = :sundryId
            ORDER BY c.changedAt DESC, c.id DESC
            """)
    List<SundryRecordChange> findHistory(@Param("sundryId") Long sundryId);
}
