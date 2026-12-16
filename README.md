# Idea Support Server (3팀)

아이디어 보조 서비스의 Kotlin / Spring Boot / MySQL 백엔드입니다. 웹 화면([HYcho13/idea-assist-demo](https://github.com/HYcho13/idea-assist-demo))을 함께 빌드해 같은 주소에서 제공하고, Android 앱도 같은 API를 씁니다.
기존 자체 회원·JWT 인증을 사용하며, 기능별 Controller → Service → Component 구조로 구현했습니다.

- **시연 주소 (main 빌드):** https://daelim.minq.live/team3/ · 상태 확인 `/team3/common/health` (`aiMode`가 gemini면 실제 AI)
- **수업 k8s (main):** k8s.minq.live, 네임스페이스 `team3`, Argo CD 앱 `classroom-team3`

## 구현한 기능 (2026-12-11 기준)

- 카테고리 조회·추가(주제를 쓰면 맞는 단어 10개 이상을 골라 생성)·연관 단어 미리보기
- 단어 3개 추출, 최대 2개 고정, 직전 단어와 겹치지 않는 리롤, 방향성
- 내 단어 직접 입력 (`POST /app/words/mine`, 사용자당 최대 30개)
- AI 아이디어 생성·다시 조합, 같은 조합 결과 재사용, 동시 생성 공유, 호출 제한(사용자 1분 10회, IP 30회)
- **스트리밍 생성** (`POST /app/ideas/stream`, `/recombine/stream`): NDJSON으로 글자를 바로 전송
- 분야별 후속 가이드: 조리법·구현 가이드·공모전 기획안·실행 계획
- **Gemini 키 관리자 API** (`PUT /admin/ai-key`): 서버 환경변수 없이 키를 AES-GCM으로 암호화해 DB에 저장하고, 재시작 없이 Gemini로 전환. 자세한 내용은 [Gemini 연결 안내](docs/GEMINI_SETUP.md)
- 링크 공유 HTML, 최신순·인기순 피드, 반응
- 회원가입·로그인·토큰 갱신(웹·앱은 게스트 계정 자동 생성)
- MySQL 스키마·단어 자동 적재(Liquibase db/v1~v8), Swagger, 공통 오류

### 단어 풀

카테고리별 단어는 음식 개발 334개, 프로그램 개발 304개, 공모전 주제선정 301개, 단어 930개입니다(기본 시드 + 표준국어대사전 검수 127개 + 일상 단어 362개, `data/curated/approved.csv`, db/v8). 단어 하나가 여러 카테고리에 연결될 수 있어 카테고리 합계가 단어 수보다 큽니다.

분야를 직접 입력하면 AI가 관련 단어를 10~20개 고르고, 10개보다 적으면 주제별로 고정된 순서의 보충 단어로 채워 "10개 미만" 오류가 나지 않습니다.
사전 후보 수집은 Actions에서 수동 실행합니다.

| 워크플로 | 출처 | Secret | 결과 |
|---|---|---|---|
| `stdict-words.yaml` | 표준국어대사전 | `STDICT_API_KEY` | `data/stdict/candidates.csv` |
| `krdict-words.yaml` | 한국어기초사전 (초급·중급, 대표 뜻, 한자어 제외) | `KRDICT_API_KEY` | `data/krdict/candidates.csv` (사이트 접속 시간 초과로 수집은 보류, 적재된 단어 없음) |

후보는 사람이 검수해 `approved.csv`에 넣고 `python3 scripts/stdict_words.py sql`로 Liquibase 시드를 만듭니다.

### AI

| 항목 | 값 |
|---|---|
| 기본 모델 | `gemini-3.5-flash-lite` (`AI_MODEL`) |
| 생각 단계 | `auto` → high (`AI_THINKING_LEVEL`) |
| 아이디어 시간 제한 | 10초 (`AI_IDEA_TIMEOUT_SECONDS`), 가이드 20초 |
| 키가 없거나 실패할 때 | mock 모드로 `시연 예시` 문장 |

## 배포

| | dev | main (시연 + 수업 k8s) |
|---|---|---|
| 시작 | dev에 병합 | dev→main PR 병합 (보호 규칙: PR + Lint and Test) |
| 워크플로 | `dev-registry.yaml` | `deploy.yaml` |
| 이미지 | `docker.minq.live/team3/idea-support-server` (`latest`) | 같은 저장소, `main`·`main-<SHA>` 태그, 웹 화면 포함 |
| 반영 | 테스트와 이미지 업로드만 (변수 `DEPLOY_SITE_FROM_DEV=true`면 시연 서버에도 배포) | 수업 배포 서버 `_cd/team3`(daelim.minq.live/team3) + `deploy-team3` 브랜치 → Argo CD |
| 배포 후 | | health·CORS 점검, Gemini 키 자동 등록, Argo CD Synced/Healthy |
| AI | | 시연 서버: Gemini (관리자 API로 등록) · k8s: `spring.yaml`의 `AI_MODE=mock` |

Actions Summary에 테스트 결과 표가 나옵니다. 부하 테스트 결과는 [docs/LOAD_TEST.md](docs/LOAD_TEST.md).

## 실행

Java 17과 MySQL 8.0이 필요합니다. 기존 기반은 Kotlin 1.9.21 / Spring Boot 3.2.1 / Gradle 8.5입니다.
로컬 실행은 `src/main/resources/.env`(`.env.template` 복사)를 사용합니다.
시연용 예시만 필요하면 같은 파일에서 `AI_MODE=mock`으로 바꿀 수 있습니다.

Docker를 사용하는 경우:

```powershell
.\scripts\start-local.ps1 -UseDocker
```

Docker 실행도 `src/main/resources/.env`를 사용합니다. 이 PC에는 프로젝트 전용 MySQL이 33306 포트에 준비되어 있어 아래 기본 명령만 실행하면 됩니다. API는 8080입니다.
기존 MySQL을 사용하는 경우 resources 안 `.env`의 DB 주소·계정·비밀번호를 수정합니다.
DB는 사전에 생성하고 해당 DB에 대한 테이블 생성·조회·수정 권한을 부여해야 합니다.

```powershell
.\scripts\start-local.ps1
```

- Swagger: [http://localhost:8080/swagger-ui/index.html](http://localhost:8080/swagger-ui/index.html)
- 상태: [http://localhost:8080/common/health](http://localhost:8080/common/health)
- 요청 예제: [docs/requests.http](docs/requests.http)

Swagger에서 회원가입 → 로그인 후 accessToken을 Authorize에 넣어 업무 API를 호출합니다.
실제 Gemini 설정은 `src/main/resources/.env`에서 `AI_MODE=gemini`, `GEMINI_API_KEY`를 지정한 뒤 재시작합니다. `AI_MODEL`은 비우면 `gemini-3.5-flash-lite`, 생각 단계(`AI_THINKING_LEVEL`)는 기본 `auto`(모델에 맞춰 가장 짧게)입니다.
모델은 해당 계정에서 사용 가능한 값을 입력합니다. 실제 모드 실패를 mock 성공으로 바꾸지 않습니다.
이 PC의 실제 환경 파일에는 `JWT_SECRET`, `SHA_KEY`, `AES_KEY`도 생성해 넣었습니다. 다른 환경은 각각 별도의 비밀값을 사용합니다.

## 문서와 유지보수

- [테스트와 React 시연 안내](docs/TESTING_AND_DEMO.md): Red → Green → Refactor 기록·빌드 결과·학생 실습
- [분야별 후속 가이드](docs/CATEGORY_GUIDES.md): 버튼별 제공 내용·사용자 카테고리 유형·신규 API
- [별도 React 데모](demo-web/README.md): 실제 백엔드를 연결한 클릭 시연 페이지
- [학생용 API 흐름 안내](docs/student-guide/API_USER_FLOW.md): 화면별 호출 순서·JSON 예제·ID 전달·오류 처리
- [배포용 Word 안내서](docs/student-guide/idea-support-api-user-flow.docx): 전체 사용자 흐름을 담은 10페이지 문서
- [온라인 MySQL ERD와 수정 원본](docs/schema/README.md): dbdiagram.io 관계도·DBML·현재 DB 구조
- [API 명세](docs/API_SPEC.md): 요청·응답·오류·프론트 연결
- [구성 및 처리 규칙](docs/BACKEND_PLAN.md): 패키지 역할·MySQL 구조·동시성·제약
- [작업 기록](docs/WORK_LOG.md): 검증 결과와 변경 내역
- [개발 규칙](Convention.md)
- [요구사항 원문](https://app.notion.com/p/3f89fa2a819d8048a0e6fca0e6645436)

기본 패키지와 Gradle group은 `com.ideasupport`, 프로젝트명은 `idea-support-server`입니다.
Controller는 기존 `@Api`/`@Auth`를 쓰고, Service는 컴포넌트 조합을, Component는 개별 처리를 맡습니다.
DTO·Entity·Repository는 각각 기존 `core/dto`, `core/entity`, `infra/repository`에 있습니다.

## 학생용 React 시연

[실습 화면 열기](http://127.0.0.1:5173/) — `demo-web`의 별도 React 페이지입니다. 기존 학생 프로젝트와 독립되어 있습니다.

```powershell
# 백엔드를 실행한 상태에서 별도 창으로 시작
.\scripts\start-demo.ps1
```

가입·로그인 → 카테고리 → 단어 고정·리롤 → Gemini 생성 → 확정·만드는 법 → 로컬 기록·링크·피드 → 다른 계정의 반응을 직접 눌러볼 수 있습니다. 오른쪽 LIVE LAB에서 실제 요청·응답을 확인합니다.

## 검증

```powershell
.\scripts\build.ps1 # 백엔드 + React 테스트 + 스타일 검사 + 두 빌드
.\scripts\test.ps1
# 폐기 가능한 별도 MySQL 테스트 DB가 있을 때 통합 테스트도 실행
$env:IDEA_TEST_DB_USER = 'YOUR_TEST_USER'
$env:IDEA_TEST_DB_PASSWORD = 'YOUR_TEST_PASSWORD'
.\scripts\test.ps1 -MySqlTestUrl 'jdbc:mysql://127.0.0.1:3306/idea_support_test?connectionTimeZone=UTC&forceConnectionTimeZoneToSession=true'
```

MySQL URL이 없으면 이 Windows PC의 격리 MySQL 테스트 DB를 33307 포트에 자동 준비합니다. 다른 환경은 `_test`로 끝나는 별도 MySQL DB 주소·계정을 지정합니다. DB 준비 실패를 건너뛰지 않고 빌드를 실패시킵니다. 일반 회원 기반 테스트 일부는 H2를 사용합니다.
실제 MySQL 8.0에서 마이그레이션·업무 API·동시 생성·캐시·공유·피드·반응을 확인했습니다.
실제 Gemini 아이디어 생성·만드는 법·같은 조합 재사용까지 확인했습니다. 별도 `demo-web`을 추가했으며 학생의 기존 프론트 소스 연동·기기 설치는 미검증입니다.
Windows의 Java 임시 경로 문제를 피하는 설정은 실행·테스트 스크립트에 포함했습니다.

## 컨테이너 빌드

기본 이미지명은 `local/idea-support-server`입니다. 원격 대상은 `containerImage` 또는 `CONTAINER_IMAGE`로 지정합니다.
Cloud Build 파일을 사용하려면 `_CONTAINER_IMAGE` 치환값이 필요합니다. 실제 배포는 위 "배포"의 Actions 워크플로가 Jib으로 빌드해 올립니다.

## 업데이트 위치

- React 시연: `demo-web/src`, 프록시: `demo-web/vite.config.js`·`proxy-paths.js`
- 테스트: `src/test`·`demo-web/src/*.test.*`, 빌드 설정: `build.gradle.kts`·`scripts/build.ps1`
- 백엔드: `src/main/kotlin/com/ideasupport`
- MySQL 스키마·시드: `src/main/resources/db` — 적용한 변경 이력은 수정하지 말고 새 changeset을 추가합니다.
- 환경: `src/main/resources/.env`·`.env.template` 및 `src/main/resources/application*.yaml`
- 프론트: API 기본 주소·기존 로그인/갱신·DTO·오류 처리
- API 변경 시 `docs/API_SPEC.md`·Swagger·`docs/student-guide`의 흐름 안내, DB 변경 시 `docs/schema/idea-support.dbml`과 온라인 ERD를 함께 갱신합니다. 구성 변경은 `docs/BACKEND_PLAN.md`, 작업 결과는 `docs/WORK_LOG.md`에 기록합니다.

실제 `.env`는 Git과 JAR에서 제외합니다. 실행 파일만 옮길 때는 환경변수로 설정하거나 프로젝트의 resources 환경 파일 경로를 유지합니다. 키 발급·실제 연결 결과는 [Gemini 연결 안내](docs/GEMINI_SETUP.md)를 참고합니다.

## sooyeon0o0 작업 내용

- **충돌 조합 모드 API**: 충돌 단어 조합 조회와 아이디어 생성 흐름을 추가하고, 모드 저장을 위한 DB 변경 및 서비스·컴포넌트 테스트를 구현했습니다.
- **이름 만들기 API**: `POST /app/ideas/{id}/names` 엔드포인트와 담백함·귀여움·힙함·고급스러움 분위기별 Gemini/mock 이름 생성을 추가했습니다. 후보 개수·길이·중복·유해 콘텐츠 검증과 재생성 variation도 포함했습니다.
- **AI 결과 10초 이내 테스트**: Chrome DevTools Network에서 `POST /team3/app/ideas/stream`을 5회 직접 측정했습니다. 5회 모두 HTTP 200·10초 이내였으며, 평균 5.46초·최대 6.15초로 목표 달성을 확인하고 결과를 문서화했습니다.
- **부하 테스트 문서화**: Locust 부하 테스트 결과를 정리했습니다.
- **CI 보완**: `main` 대상 Pull Request에서도 필수 Lint and Test 검사가 실행되도록 배포 워크플로 조건을 정리했습니다.
- 기능 구현 후 Kotlin 컴파일, 소규모 테스트와 코드 스타일 검사를 수행했습니다.

### 테스트한 내용

- **백엔드 자동 테스트**: `compileKotlin`·`compileTestKotlin` 컴파일, `smallTest` 154개, `ktlintCheck`를 실행해 모두 통과하는 것을 확인했습니다.
- **AI 결과 5초 이내 테스트**: Gemini 모드의 `POST /team3/app/ideas/stream`을 Chrome DevTools Network로 5회 측정했습니다. 5회 모두 HTTP 200이었고 평균 1.38초·최대 1.51초로 5초 이내 목표를 달성했습니다.
- **AI 결과 10초 이내 테스트**: 품질 우선 설정에서 같은 스트리밍 API를 5회 다시 측정했습니다. 5회 모두 HTTP 200·10초 이내였고 평균 5.46초·최대 6.15초였습니다.
- **Locust 부하 테스트**: 로그인 후 카테고리 조회와 단어 3개 추출 시나리오를 10명·30명 사용자로 각각 2분간 실행했습니다. 10명은 4.98 RPS·95%ile 26ms, 30명은 15.23 RPS·95%ile 21ms였으며 두 테스트 모두 실패 0건이었습니다.
- **CI 확인**: GitHub Actions의 프론트 테스트와 백엔드 Lint and Test 결과를 확인하고 실패 0건을 확인했습니다.
