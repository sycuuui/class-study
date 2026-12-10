# 수강신청 서버 — 동시성 제어 전략 비교

한정된 정원의 강좌에 다수의 학생이 동시에 수강신청을 요청할 때 생기는 **정원 초과(overbooking)** 문제를,
서로 다른 4가지 동시성 제어 전략으로 해결하고, 같은 조건에서 정합성과 성능을 비교했습니다.

## 기술 스택

Java 17, Spring Boot 3.2.2, Spring Data JPA, MySQL(Docker), Redis(Docker), Spring Retry,
Testcontainers(MySQL/Redis), k6(부하 테스트), InfluxDB + Grafana(측정 결과 시각화)

## 문제 정의

- **write-skew**: 같은 학생이 "서로 다른 두 강좌"에 동시에 신청하면, 각 요청이 서로 다른 Course row를 잠그기
  때문에 학점 및 시간표 검증이 서로의 변경을 보지 못하고 둘 다 통과해버린다 
  - 강좌 단위 락만으로는 막을 수 없는 레이스 컨디션 발생
   → Student row에도 비관적 락을 추가해 해결 (락 순서는 `student → course`로 고정해 데드락 회피)

## 아키텍처

```
Controller → Service(공통 검증: 중복/학점/시간표/Student 락) → CapacityReservationStrategy(전략별 자리 확보) → Repository
```

- `CapacityReservationStrategy` 인터페이스로 "자리 확보" 로직만 추상화하고, `enrollment.strategy` 설정값으로
  런타임에 구현체 하나를 선택(`@ConditionalOnProperty`).

## 동시성 제어 전략 4가지

| 전략 | 동작 |
|---|---|
| 비관적 락 (`PessimisticLockStrategy`) | `SELECT ... FOR UPDATE`로 Course row를 잠그고 확인 후 증가 |
| 낙관적 락 + 재시도 (`OptimisticLockStrategy`) | `@Version`으로 충돌을 감지하고, 실패 시 랜덤 backoff를 둔 재시도로 복구 |
| 원자적 UPDATE (`AtomicUpdateStrategy`) | `UPDATE course SET enrolled=enrolled+1 WHERE enrolled<capacity` 한 줄로 락 없이 원자성 확보 |
| Redis DECR (`RedisStrategy`) | Redis를 자리 확보의 단일 소스로 사용, DB 트랜잭션/락을 거치지 않음 |

## 트러블슈팅

- **write-skew**: 공통 Student 락으로 해결
- **낙관적 락의 자기 호출 문제**: 같은 클래스 내부에서 메서드를 호출하면 Spring AOP 프록시를 거치지 않아
  `@Retryable`이 동작하지 않는다 
  -  재시도 호출을 별도 클래스(`RetryWrapper`)로 분리해 해결.
- **Redis의 dual-write 문제**: Redis와 DB 트랜잭션은 서로 다른 시스템이라 하나로 묶을 수 없다. DB 트랜잭션이
  롤백돼도 Redis의 DECR은 자동으로 되돌아가지 않는다 
  - `@TransactionalEventListener(phase = AFTER_ROLLBACK)`로 트랜잭션이 실제로 롤백될 때만 Redis 카운터를 복구하도록 구현하고, 테스트를 통해 복구 여부를 검증
- **Redis 장애 대응**: Redis 연결 실패 시 500(서버 오류)이 아니라 503(일시적 장애)으로 명확히 응답하도록
  `GlobalExceptionHandler`에서 `RedisConnectionFailureException`을 처리.

## 검증

- 전략 4개 × 테스트 3종(정원초과 0건 / write-skew 0건 / 중복신청 0건) = **12/12 통과**.
  `@TestPropertySource` + 클래스 상속으로 전략별 Spring 컨텍스트를 분리해 동일한 테스트를 전략마다 자동 실행.
- Testcontainers로 MySQL·Redis를 실제 환경과 동일하게 띄워 테스트 — H2 같은 인메모리 대체재를 쓰지 않음.

## 성능 비교 (k6 부하 테스트)

강좌 1개(정원 100명)에 500명이 동시 신청하는 시나리오를 전략별로 동일하게 **5회 반복 실행한 평균**.

| 전략 | TPS(평균) | avg 응답시간 | p95 응답시간 | 정원 초과 |
|---|---|---|---|---|
| 비관적 락 | 547/s | 681ms | 880ms | 0건 |
| 낙관적 락 | 325/s | 1.58s | 1.85s | 0건 |
| 원자적 UPDATE | 402/s | 926ms | 1.27s | 0건 |
| **Redis DECR** | **1222/s** | **340ms** | **476ms** | 0건 |

✅500명 중 100명만 성공, 400명은 409로 정상 거절로 테스트 완료 (매 실행마다 동일)

**결론**: 추가 인프라 없이 단순하게 정합성과 성능을 같이 얻고 싶다면 원자적 UPDATE가 합리적인 절충점이고,
트래픽이 매우 크고 Redis 운영/장애 대응 체계가 갖춰진 환경이라면 Redis DECR이 더 유리하다.

## 프로젝트 구조

```
com.musinsa.course
├── domain/
│   ├── enrollment/
│   │   ├── api/                     EnrollmentsController
│   │   ├── service/                 EnrollmentService, validator/
│   │   │   └── wrapper/             RetryWrapper (자기 호출 문제 해결용 분리)
│   │   ├── strategy/                CapacityReservationStrategy와 구현체 4종
│   │   │   └── config/              RetryConfig
│   │   └── dto/event/               SeatReservedEvent (롤백 보정용)
│   ├── course / student / professor / department
│       각자 entity/repository/service/api로 레이어드 구성
└── global/
    ├── exception/                   ErrorCode, GlobalExceptionHandler
    ├── config/                      RedisConfig
    └── util/redis/                  RedisClient
```
