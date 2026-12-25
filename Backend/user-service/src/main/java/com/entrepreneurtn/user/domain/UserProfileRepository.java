package com.entrepreneurtn.user.domain;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.time.LocalDateTime;

public interface UserProfileRepository extends JpaRepository<UserProfile, String> {

    // PostgreSQL et H2 en MODE=PostgreSQL : ne pas faire un find puis insert, sujet aux courses.
    @Modifying
    @Query(value = """
            INSERT INTO user_profiles (user_id, updated_at) VALUES (:userId, :updatedAt)
            ON CONFLICT DO NOTHING
            """, nativeQuery = true)
    int insertIfAbsent(@Param("userId") String userId, @Param("updatedAt") LocalDateTime updatedAt);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            UPDATE UserProfile p SET p.phone = :phone, p.company = :company, p.region = :region,
                p.bio = :bio, p.updatedAt = :updatedAt WHERE p.userId = :userId
            """)
    int updateProfile(@Param("userId") String userId, @Param("phone") String phone,
                      @Param("company") String company, @Param("region") String region,
                      @Param("bio") String bio, @Param("updatedAt") Instant updatedAt);
}
