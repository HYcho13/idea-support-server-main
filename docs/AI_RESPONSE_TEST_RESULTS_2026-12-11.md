# AI 결과 응답 시간 테스트 결과

## 1. 테스트 개요

| 항목 | 내용 |
| --- | --- |
| 테스트 일자 | 2026-12-11 (KST) |
| 테스트 목표 | AI 결과를 5초 이내에 제공하는지 확인 |
| 프론트엔드 | 로컬 실행 (`http://127.0.0.1:5180/`) |
| 대상 서버 | `https://daelim.minq.live/team3` |
| 대상 API | `POST /team3/app/ideas/stream` |
| AI 모드 | Gemini |
| 측정 도구 | Chrome DevTools Network (`Fetch/XHR`) |
| 성공 기준 | HTTP 200 응답 및 전체 응답 시간 5초 이하 |

테스트 전 서버 상태 확인 결과는 `status: ok`, `database: up`, `aiMode: gemini`, `seedReady: true`였다.

## 2. 테스트 방법

1. 최신 프론트엔드 `master`와 백엔드 `dev` 소스를 확인했다.
2. 로컬 프론트엔드를 실행하고 배포 백엔드에 연결했다.
3. Chrome DevTools의 Network 탭에서 `Fetch/XHR` 요청만 표시했다.
4. AI 아이디어 생성을 5회 실행했다.
5. 각 `stream` 요청의 HTTP 상태 코드와 Network `Time`을 기록했다.
6. 요청 상세 화면에서 실제 URL과 Timing의 전체 소요 시간을 확인했다.

## 3. 측정 결과

| 회차 | API | 상태 코드 | 전체 응답 시간 | 5초 이내 |
| ---: | --- | ---: | ---: | :---: |
| 1 | `/team3/app/ideas/stream` | 200 | 1.47초 | 통과 |
| 2 | `/team3/app/ideas/stream` | 200 | 1.36초 | 통과 |
| 3 | `/team3/app/ideas/stream` | 200 | 1.40초 | 통과 |
| 4 | `/team3/app/ideas/stream` | 200 | 1.51초 | 통과 |
| 5 | `/team3/app/ideas/stream` | 200 | 1.16초 | 통과 |

### 측정값 요약

| 지표 | 결과 |
| --- | ---: |
| 성공 요청 | 5/5회 (100%) |
| 평균 응답 시간 | 1.38초 |
| 중앙값 | 1.40초 |
| 최소 응답 시간 | 1.16초 |
| 최대 응답 시간 | 1.51초 |
| 기준 대비 최대 여유 시간 | 3.49초 |

평균 응답 시간은 `(1.47 + 1.36 + 1.40 + 1.51 + 1.16) / 5 = 1.38초`로 계산했다.

## 4. 상세 확인 결과

선택한 1회 요청의 Chrome DevTools Timing 결과는 다음과 같다.

| 구간 | 소요 시간 |
| --- | ---: |
| Queueing | 0.58 ms |
| Stalled | 0.43 ms |
| Request sent | 0.16 ms |
| Waiting for server response | 930.64 ms |
| Content download | 539.39 ms |
| 전체 | 1.47초 |

Headers에서 다음 내용도 확인했다.

- Request URL: `https://daelim.minq.live/team3/app/ideas/stream`
- Request Method: `POST`
- Status Code: `200 OK`
- Content-Type: `application/x-ndjson;charset=UTF-8`

## 5. 판정

| 목표 | 결과 | 근거 |
| --- | --- | --- |
| AI 결과 5초 이내 | **달성** — 평균 1.38초, 최대 1.51초 | AI 생성 API 5회 모두 HTTP 200이며 전체 응답 시간이 5초 이하 |

5회 모두 성공했고 가장 오래 걸린 요청도 1.51초였으므로, **AI 결과 5초 이내 제공 목표를 달성했다.**

## 6. 증빙 캡처

- `codex-clipboard-e2db684b-6765-4210-b2f5-64609b8191c5.png`: 5회 요청의 상태 코드 및 응답 시간
- `codex-clipboard-3bf3107a-127a-4bbc-9022-3fe0fc730170.png`: API URL, POST 방식 및 `200 OK` 확인
- `codex-clipboard-38ff541f-bef2-4a20-abaa-501f34e24a41.png`: 선택 요청의 전체 Timing `1.47초` 확인

## 7. 측정 범위 및 주의사항

- 이번 결과는 단일 브라우저에서 순차적으로 5회 실행한 기능 응답 시간 측정이다.
- 동시 사용자 증가에 따른 성능을 확인하는 부하 테스트 결과는 아니다.
- Network의 전체 시간에는 서버 응답 대기와 스트리밍 콘텐츠 다운로드 시간이 포함된다.
- 네트워크 상태와 Gemini 서비스 상태에 따라 측정값은 달라질 수 있다.
