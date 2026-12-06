# 인프라 띄우기
docker start course-mysql course-redis

# 전략 선택
application.yml에서 전략 변경

# 애플리케이션 실행
./gradlew bootRun

# 상태 리셋
bash scripts/reset_load_course_test.sh

# k6실행
k6 run scripts/k6/enroll_test.js
(k6 run --out influxdb=http://localhost:8086/k6 scripts/k6/enroll_test.js )
## 결과 파일 남기기
k6 run --out json=results/result.json  
scripts/k6/enroll_test.js