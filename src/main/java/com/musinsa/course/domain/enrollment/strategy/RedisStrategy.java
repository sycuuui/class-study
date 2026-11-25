package com.musinsa.course.domain.enrollment.strategy;

import com.musinsa.course.domain.course.entity.Course;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class RedisStrategy implements CapacityReservationStrategy {
    @Override
    public Course reserveSeat(long courseId) {
        return null;
    }

    @Override
    public Course releaseSeat(long courseId) {
        return null;
    }
}
