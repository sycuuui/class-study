package com.musinsa.course.global.util.redis;

import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class RedisClient {

    private final RedisTemplate<String, Object> redisTemplate;

    /**
     * Redis에 값 삽입하는 메소드
     * @param key - 삽입하고자 하는 데이터의 key
     * @param value - 삽입하고자 하는 데이터의 value
     */
    public void setValue(String key, String value) {
        ValueOperations<String, Object> values = redisTemplate.opsForValue();
        values.set(key,value);
    }

    public String getCapacityKey(long courseId){
        return "course:" + courseId + ":remain";
    }

    /**
     * Redis에서 key값을 기반으로 value를 찾아서 반환하는 메소드
     * @param key - value를 찾을 데이터의 key 값
     * @return - 해당 데이터의 value 반환
     */
    public String getValue(String key) {
        ValueOperations<String, Object> values = redisTemplate.opsForValue();

        if(values.get(key) == null) {
            return "";
        }

        return values.get(key).toString();
    }

    /**
     * Redis에서 key에 해당하는 데이터를 삭제하는 메소드
     * @param key - 삭제할 데이터의 key를 의미
     */
    public void deleteValue(String key) {
        redisTemplate.delete(key);
    }

    public void incrValue(String key){
        redisTemplate.opsForValue().increment(key, 1);
    }

    public Long decrValue(String key){
        return redisTemplate.opsForValue().decrement(key,1);
    }
}