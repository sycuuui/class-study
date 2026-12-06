package com.musinsa.course.domain.enrollment.strategy;


import com.musinsa.course.domain.course.entity.Course;
import com.musinsa.course.domain.course.enumate.ScheduleDay;
import com.musinsa.course.domain.department.entity.Department;
import com.musinsa.course.domain.enrollment.EnrollmentTestSupport;
import com.musinsa.course.domain.professor.entity.Professor;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;

abstract class StrategyComparsionTest extends EnrollmentTestSupport {
    @Test
    @DisplayName("정원 초과 0건")
    void capacityNotExceeded() throws InterruptedException {
        // given
        Department department = saveDepartment();
        Professor professor = saveProfessor(department);
        int capacity = 20;
        Course course = saveCourse("자료구조", capacity,
                ScheduleDay.MONDAY, 540, 630, department, professor);
        long courseId = course.getId();

        int studentCount = 60;
        List<Long> studentIds = new ArrayList<>();
        for (int i = 0; i < studentCount; i++) {
            studentIds.add(saveStudent(18, department).getId());
        }

        // when: 모든 스레드를 동시에 출발시켜 신청
        ExecutorService pool = Executors.newFixedThreadPool(32);
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(studentCount);
        AtomicInteger success = new AtomicInteger();
        AtomicInteger failure = new AtomicInteger();

        for (Long studentId : studentIds) {
            pool.submit(() -> {
                try {
                    start.await();
                    retryWrapper.requestEnrollmentWithRetry(studentId,courseId);
                    success.incrementAndGet();
                } catch (Exception e) {
                    failure.incrementAndGet();
                } finally {
                    done.countDown();
                }
            });
        }
        start.countDown();
        boolean finished = done.await(30, TimeUnit.SECONDS);
        pool.shutdownNow();

        // then
        assertThat(finished).isTrue();
        assertThat(success.get()).isEqualTo(capacity);
        assertThat(failure.get()).isEqualTo(studentCount - capacity);
        assertThat(enrollmentRepository.countByCourse(course)).isEqualTo(capacity);
    }

    @Test
    @DisplayName("write-skew 0건 (같은 학생, 겹치는 다른 두 강좌)")
    void writeSkewNotHappens() throws Exception {
        // courseConcurrency()와 거의 동일
        // 학생 1명, 겹치는 강좌 2개
        // 둘 다 동시 신청 → 둘 중 정확히 1개만 성공해야 함
        // given
        Department department = saveDepartment();
        Professor professor = saveProfessor(department);
        int capacity = 20;
        List<Long> courseIds = new ArrayList<>();
        Course course1 = saveCourse("자료구조", capacity,
                ScheduleDay.MONDAY, 540, 630, department, professor);
        Course course2 = saveCourse("알고리즘", capacity,
                ScheduleDay.MONDAY, 600, 700, department, professor);

        courseIds.add(course1.getId());
        courseIds.add(course2.getId());

        int courseCount = 2;

        Long studentId = saveStudent(18, department).getId();

        // when: 모든 스레드를 동시에 출발시켜 신청
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(courseCount);
        AtomicInteger success = new AtomicInteger();
        AtomicInteger failure = new AtomicInteger();

        for (Long courseId : courseIds) {
            pool.submit(() -> {
                try {
                    start.await();
                    retryWrapper.requestEnrollmentWithRetry(studentId, courseId);
                    success.incrementAndGet();
                } catch (Exception e) {
                    failure.incrementAndGet();
                } finally {
                    done.countDown();
                }
            });
        }
        start.countDown();
        boolean finished = done.await(10, TimeUnit.SECONDS);
        pool.shutdownNow();

        // then
        assertThat(finished).isTrue();
        assertThat(success.get()).isEqualTo(1);
        assertThat(failure.get()).isEqualTo(1);
    }

    @Test
    @DisplayName("중복 신청 0건 (같은 학생, 같은 강좌 동시 N회)")
    void duplicateEnrollmentNotHappens() throws Exception {
        // 학생 1명, 강좌 1개(capacity 넉넉하게, 예: 20)
        // 같은 (studentId, courseId)로 10개 스레드가 동시에 신청
        // success == 1, failure == 9 검증
        // + enrollmentRepository.countByCourse(course) == 1 로 DB까지 확인

        // given
        Department department = saveDepartment();
        Professor professor = saveProfessor(department);
        int capacity = 20;
        Course course = saveCourse("자료구조", capacity,
                ScheduleDay.MONDAY, 540, 630, department, professor);

        Long studentId = saveStudent(18, department).getId();

        // when: 모든 스레드를 동시에 출발시켜 신청
        ExecutorService pool = Executors.newFixedThreadPool(10);
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(10);
        AtomicInteger success = new AtomicInteger();
        AtomicInteger failure = new AtomicInteger();

        for (int i = 0; i < 10; i++){
            pool.submit(() -> {
                try {
                    start.await();
                    retryWrapper.requestEnrollmentWithRetry(studentId, course.getId());
                    success.incrementAndGet();
                } catch (Exception e) {
                    failure.incrementAndGet();
                } finally {
                    done.countDown();
                }
            });
        }

        start.countDown();
        boolean finished = done.await(10, TimeUnit.SECONDS);
        pool.shutdownNow();

        // then
        assertThat(finished).isTrue();
        assertThat(success.get()).isEqualTo(1);
        assertThat(failure.get()).isEqualTo(9);
        assertThat(enrollmentRepository.countByCourse(course)).isEqualTo(1);
    }
}
