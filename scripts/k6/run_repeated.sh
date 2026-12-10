#!/bin/bash
# 같은 전략(enrollment.strategy)으로 k6 부하 테스트를 N회 반복 실행하고 평균을 낸다.
# 전략 전환/앱 재시작은 이 스크립트가 하지 않는다 — 실행 전에 미리 원하는 전략으로
# application.yml을 설정하고 애플리케이션을 띄워둔 상태여야 한다.
#
# 사용법: bash scripts/k6/run_repeated.sh <strategy_label> [runs]
#   strategy_label: 결과 파일 이름에 쓸 라벨 (예: pessimistic, optimistic, atomic, redis)
#   runs: 반복 횟수 (기본 5)

set -e

STRATEGY_LABEL="${1:?사용법: bash scripts/k6/run_repeated.sh <strategy_label> [runs]}"
RUNS="${2:-5}"

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
PROJECT_ROOT="$(cd "$SCRIPT_DIR/../.." && pwd)"
RESULTS_DIR="$PROJECT_ROOT/results/repeated_${STRATEGY_LABEL}"

mkdir -p "$RESULTS_DIR"

echo "=== [$STRATEGY_LABEL] k6 ${RUNS}회 반복 실행 ==="

for i in $(seq 1 "$RUNS"); do
  echo "--- run $i/$RUNS ---"
  bash "$PROJECT_ROOT/scripts/reset_load_course_test.sh"

  SUMMARY_FILE="$RESULTS_DIR/run${i}_summary.json"
  k6 run \
    --summary-export="$SUMMARY_FILE" \
    "$SCRIPT_DIR/enroll_test.js" \
    > "$RESULTS_DIR/run${i}.log" 2>&1

  echo "완료: $SUMMARY_FILE"
done

echo ""
echo "=== [$STRATEGY_LABEL] ${RUNS}회 평균 ==="

jq -s '
  {
    tps_avg:        (map(.metrics.http_reqs.rate) | add / length),
    duration_avg:   (map(.metrics.http_req_duration.avg) | add / length),
    duration_p95:   (map(.metrics.http_req_duration["p(95)"]) | add / length)
  }
' "$RESULTS_DIR"/run*_summary.json
