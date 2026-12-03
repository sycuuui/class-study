package com.musinsa.course.domain.enrollment.strategy;

import com.musinsa.course.domain.course.entity.Course;
import com.musinsa.course.domain.course.repository.CourseRepository;
import com.musinsa.course.global.exception.ApplicationException;
import com.musinsa.course.global.exception.ErrorCode;
import com.musinsa.course.global.util.redis.RedisClient;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import static com.musinsa.course.global.exception.ErrorCode.CAPACITY_EXCEEDED;

@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "enrollment.strategy", havingValue = "redis")
public class RedisStrategy implements CapacityReservationStrategy {
    final RedisClient redisClient;
    final CourseRepository courseRepository;

    @Override
    public Course reserveSeat(long courseId) {
        String key = redisClient.getCapacityKey(courseId);
        Long state = redisClient.decrValue(key);
        if(state<0) {
            redisClient.incrValue(key);
            throw new ApplicationException(CAPACITY_EXCEEDED);
        }
        return courseRepository.findCourseById(courseId)
                .orElseThrow(() -> new ApplicationException(ErrorCode.COURSE_NOT_FOUND));
    }

    @Override
    public Course releaseSeat(long courseId) {
        String key = redisClient.getCapacityKey(courseId);
        redisClient.incrValue(key);

        return courseRepository.findCourseById(courseId)
                .orElseThrow(() -> new ApplicationException(ErrorCode.COURSE_NOT_FOUND));
    }
}
