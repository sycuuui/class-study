import http from "k6/http";
import { check } from "k6";

//정원 100명에 500이 동시 신청
//응답 시간을 측정하여 전략 4개 비교
export const options = {
    scenarios: {
        capacity_test: {
            executor: "per-vu-iterations", //각 VU가 정확히 지정된 횟수 실행
            vus: 500, //500명이 각자 딱 1번씩 신청
            iterations: 1,   // 각 VU가 정확히 1번만 - 중복 신청이 생기지 않게
        },
    },
};

const BASE_URL = 'http://localhost:8080';
const COURSE_ID = 1;

//k6가 각 VU마다 반복 실행하는 메인 로직 - 1번 실행 당 신청 요청 1건

export default function () {
    const payload = JSON.stringify({
        studentId: __VU, //k6 내장 변수: 사용자의 고유 번호
        courseId: COURSE_ID,
    });
    const params = {
        headers: { 'Content-Type': 'application/json' },
    };
    const res = http.post(`${BASE_URL}/enrollment`, payload, params);
    check(res, {
        //상태코드 0이면 요청 자체 실패
        'is status not 0' : (r) => r.status !==0,
    });
}