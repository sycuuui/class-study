package com.musinsa.course.domain.course.repository;

import com.musinsa.course.domain.course.entity.Course;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.*;

import java.util.List;
import java.util.Optional;

public interface CourseRepository extends JpaRepository<Course, Long> {
    Optional<Course> findCourseById(Long id);
    /**
     * 전체 강좌 페이징 조회.
     * @EntityGraph로 department/professor를 함께 로딩(fetch join) → 목록 DTO 변환 시 N+1 방지.
     * (department/professor는 to-one이라 페이징과 함께 써도 안전)
     */
    @EntityGraph(attributePaths = {"department", "professor"})
    Page<Course> findAll(Pageable pageable);

    /** 학과별 강좌 페이징 조회 (departmentId 필터). N+1 방지를 위해 동일하게 EntityGraph 적용. */
    @EntityGraph(attributePaths = {"department", "professor"})
    Page<Course> findByDepartment_Id(Long departmentId, Pageable pageable);

    /** A가 잡으면 B는 커밋될 때까지 대기. PESSIMISTIC_READ는 공유 락*/
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT c FROM Course c WHERE c.id = :id AND c.deletedAt IS NULL")
    Optional<Course> findCourseWithPessimisticLock(Long id);

    @Lock(LockModeType.OPTIMISTIC)
    @Query("SELECT c FROM Course c WHERE c.id = :id AND c.deletedAt IS NULL")
    Optional<Course> findCourseWithOptimisticLock(Long id);

    @Modifying
    @Query("UPDATE Course c SET c.enrolled = c.enrolled+1 WHERE c.id = :id AND c.enrolled < c.capacity AND c.deletedAt IS NULL")
    int updateCourseByCapacityIsLessThanEnrolled(Long id);

    @Modifying
    @Query("UPDATE Course c SET c.enrolled = c.enrolled-1 WHERE c.id = :id AND c.deletedAt IS NULL")
    void decreaseCourseEnrolled(Long id);
}
