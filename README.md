# 가맹점 결제·정산 서버

쇼핑몰(가맹점)의 결제를 승인하고 취소한 뒤, 그 결과를 가맹점에 알리고 정산 금액을 계산하는 PG 역할의 서버입니다.
**같은 주문이 두 번 결제되거나, 결제한 금액보다 많이 취소되거나, 결제 결과가 가맹점에 전달되지 않는 일이 없게** 만드는 데 중점을 뒀습니다.

- **데모:** https://payment-settlement-server.onrender.com (**체험용으로 들어가기**를 누르세요)
- **개발:** 2026.12, 1인 개발 (AI 활용)
- **기술:** Java 21, Spring Boot 4, Spring Data JPA, MySQL 8, Flyway, JUnit, Docker, GitHub Actions

> 실제 돈이 오가지 않는 모의 결제 서버입니다. 카드번호는 받지도, 저장하지도 않습니다.
> 무료 서버를 사용해 15분 동안 접속이 없으면 대기 상태가 됩니다. 이때는 첫 화면이 열리기까지 1분 이상 걸릴 수 있습니다.

![관리 화면](docs/console.png)

테스트 결제, 부분 취소, 결제통보, 정산 금액을 바로 확인할 수 있습니다.
직접 만든 [밀키트 쇼핑몰](https://k-food-mealkit.onrender.com)에서 주문하면 이 서버로 결제되고, 여기서 취소하면 쇼핑몰 주문에 환불로 표시됩니다.

## 진행 상황

- [x] 1단계: 결제 승인, 조회, 부분 취소
- [x] 2단계: 가맹점에 결제통보 보내기 (서명, 실패하면 다시 보내기)
- [x] 3단계: 수수료 계산과 정산
- [x] 4단계: 관리 화면
- [x] 5단계: [밀키트 쇼핑몰](https://github.com/ekong8/Meal-kit-Website) 연결

## 해결한 문제

| 문제 | 해결 |
| --- | --- |
| 결제 버튼을 두 번 누르거나 응답이 늦어 다시 요청하면 두 번 결제될 수 있음 | `가맹점 + 주문번호`에 UNIQUE 제약을 걸고, 이미 결제된 주문이면 기존 결과를 응답 |
| 취소 요청이 동시에 들어오면 결제 금액보다 많이 취소될 수 있음 | 결제 행을 잠근 뒤(`SELECT ... FOR UPDATE`) 남은 금액을 확인하고 취소 |
| 같은 취소 요청이 다시 오면 두 번 취소될 수 있음 | 가맹점이 보낸 취소 번호(`cancelId`)로 이미 처리한 요청인지 확인 |
| 결제는 됐는데 서버가 꺼져 통보를 못 보낼 수 있음 | 보낼 통보를 결제와 같은 트랜잭션에서 DB에 저장하고, 전송은 따로 처리 |
| 가맹점 서버가 잠시 꺼져 있으면 통보가 사라짐 | 1분, 5분, 30분, 2시간 뒤에 다시 보내고, 모두 실패하면 직접 다시 보낼 수 있게 함 |
| 누군가 가짜 결제통보를 보낼 수 있음 | 가맹점과 나눠 가진 비밀키로 서명(HMAC-SHA256) |
| 서버가 여러 대면 같은 통보를 겹쳐 보낼 수 있음 | 조건부 UPDATE로 먼저 표시한 한 곳만 전송 |
| 여러 번 나눠 취소하면 버린 1원이 쌓여 수수료가 맞지 않음 | 환급액을 `취소 후 수수료 - 취소 전 수수료`로 계산해, 전액 취소하면 정확히 0원이 되게 함 |
| 취소가 결제보다 많은 날은 정산 금액이 마이너스가 됨 | 지급하지 않고 다음 정산에서 차감 |
| 정산이 두 번 실행되면 두 번 지급될 수 있음 | 가맹점을 잠그고, `가맹점 + 거래일`에 UNIQUE 제약을 걸어 하루에 한 번만 생성 |
| 배포한 뒤 결제가 모두 실패함 (테스트는 MySQL, 배포는 TiDB) | Hibernate가 만드는 `FOR UPDATE OF 별칭`을 TiDB가 테이블 이름으로 읽는 것이 원인. 두 DB가 모두 이해하는 `FOR UPDATE`만 쓰도록 바꾸고, 실제 SQL을 확인하는 테스트 추가 |
| 다른 가맹점의 결제를 조회하거나 취소할 수 있음 | API 키로 가맹점을 확인하고, 자기 결제만 찾도록 조회 |
| DB가 유출되면 API 키가 그대로 드러남 | 키 원문 대신 SHA-256 해시만 저장 |

동시 요청 20개를 보내는 테스트로 중복 결제와 초과 취소가 생기지 않는 것을 확인합니다.

## API

모든 요청에 `X-API-KEY` 헤더가 필요합니다. 서버를 실행하고 `/docs`에 들어가면 브라우저에서 바로 호출해 볼 수 있습니다.

| 메서드 | 주소 | 기능 |
| --- | --- | --- |
| POST | `/v1/payments` | 결제 승인 |
| GET | `/v1/payments?page=0` | 결제 목록 (최근 20건씩) |
| GET | `/v1/payments/{tid}` | 결제 조회 |
| POST | `/v1/payments/{tid}/cancels` | 전액 또는 부분 취소 |
| GET | `/v1/payments/{tid}/notifications` | 통보 내역 조회 |
| POST | `/v1/notifications/{eventId}/resend` | 통보 다시 보내기 |
| GET | `/v1/settlements?from=2026-12-01&to=2026-12-31` | 정산 내역 조회 |
| GET | `/v1/settlements/upcoming` | 정산 예정 금액 |
| GET | `/v1/me` | 내 가맹점 정보 |

```bash
curl http://localhost:8080/v1/payments \
  -H "X-API-KEY: demo-key" -H "Content-Type: application/json" \
  -d '{"orderNo":"ORDER-0001","productName":"불고기 밀키트","amount":15000,"card":"SUCCESS"}'
```

`card`에 `SUCCESS` 대신 `LIMIT_EXCEEDED`, `EXPIRED`를 넣으면 카드 거절 상황을 시험할 수 있습니다.

### 결제 상태

| 상태 | 뜻 | 다음 상태 |
| --- | --- | --- |
| `READY` | 저장됨, 승인 전 | `APPROVED`, `DECLINED` |
| `APPROVED` | 승인됨 | `PARTIAL_CANCELED`, `CANCELED` |
| `DECLINED` | 카드 거절 | 같은 주문번호로 다시 결제 가능 |
| `PARTIAL_CANCELED` | 일부 금액 취소 | `CANCELED` |
| `CANCELED` | 전액 취소 | 없음 |

## 결제통보

승인되거나 취소되면 가맹점이 등록한 주소로 결과를 보냅니다. 가맹점이 5초 안에 2xx로 응답하면 성공입니다.

```
결제 저장 + 통보 저장 (한 트랜잭션)
        ↓
1초마다 보낼 통보 확인 → 전송 → 2xx면 SENT
                              → 실패하면 나중에 다시, 5번 모두 실패하면 FAILED
```

```http
POST {가맹점 주소}
X-Timestamp: 1798221600
X-Signature: HMAC-SHA256(비밀키, "{X-Timestamp}.{본문}")

{"eventId":"...","type":"PAYMENT_APPROVED","mid":"demo-mealkit","tid":"T...","orderNo":"ORDER-0001",
 "status":"APPROVED","amount":15000,"canceledAmount":0,"remainingAmount":15000,"approveNo":"12345678",
 "occurredAt":"..."}
```

**가맹점이 지킬 것**

1. 본문을 받은 그대로 서명을 다시 계산해 `X-Signature`와 비교하고, `X-Timestamp`가 너무 오래됐으면 거절합니다.
2. 응답이 늦으면 같은 통보가 두 번 갈 수 있습니다. `eventId`가 이미 처리한 값이면 2xx만 응답합니다.
3. 다시 보내는 동안 순서가 바뀔 수 있습니다. 최종 상태는 결제 조회 API로 확인합니다.

## 정산

결제와 취소를 한 줄씩 쌓아 두고(결제는 +, 취소는 -), 하루가 끝나면 합계를 내 정산을 만듭니다.

```
지급할 금액 = 결제 합계 - 취소 합계 - 수수료 - 부가세 + 앞 정산에서 넘어온 금액(0 또는 음수)
```

| 예시 (수수료 3%) | 금액 |
| --- | --- |
| 결제 15,000원 + 10,000원 | 25,000원 |
| 수수료 3% | -750원 |
| 수수료의 부가세 10% | -75원 |
| **지급할 금액** | **24,175원** |

- 날짜는 한국 시간 기준이며, 거래일에서 영업일 3일 뒤를 지급 예정일로 계산합니다.
- 서버가 켜질 때와 매시 10분에 어제까지의 거래 중 정산하지 않은 것을 찾습니다. 서버가 며칠 꺼져 있었어도 빠진 날짜부터 차례로 정산합니다.
- 결제할 때의 수수료율을 함께 저장해, 계약이 바뀐 뒤 취소해도 결제할 때 받은 만큼 돌려줍니다.

## 구조

```
요청 → ApiKeyInterceptor (가맹점 확인)
     → PaymentController  (입력값 검증, 응답)
     → PaymentService     (트랜잭션, 잠금)
     → Payment            (상태와 금액 규칙)
     → PaymentRepository  → MySQL

NotificationScheduler → NotificationSender → 가맹점 서버
SettlementJob         → SettlementCreator  → 일별 정산
```

| 폴더 | 내용 |
| --- | --- |
| `merchant` | 가맹점, API 키 확인 |
| `payment` | 결제 승인, 조회, 취소 |
| `notification` | 결제통보 저장, 전송, 다시 보내기 |
| `settlement` | 수수료 계산, 일별 정산 |
| `common` | 오류 응답, 웹 설정, 자동 실행 설정 |
| `resources/static` | 관리 화면 (HTML, CSS, JavaScript) |
| `resources/db/migration` | 테이블 생성 SQL (Flyway) |

## 실행 방법

Docker가 있으면 한 번에 실행할 수 있습니다.

```bash
docker compose up --build    # http://localhost:8080
```

API 문서(`/docs`)에서는 **Authorize**를 누르고 `demo-key`를 넣으면 됩니다.

| 환경 변수 | 설명 |
| --- | --- |
| `DB_HOST`, `DB_PORT`, `DB_USERNAME`, `DB_PASSWORD` | MySQL 접속 정보 |
| `DB_SSL_MODE` | TLS 설정. TiDB Cloud는 `VERIFY_IDENTITY` |
| `DEMO_API_KEY` | 체험용 가맹점의 API 키. 관리 화면에서 공개되므로 체험용으로만 사용. 비워 두면 만들지 않음 |
| `DEMO_NOTIFY_URL`, `DEMO_NOTIFY_SECRET` | 체험용 가맹점이 통보받을 주소와 서명용 비밀키 |

## 테스트

Java 21이 필요합니다.

```bash
docker compose up -d db
./mvnw test    # Windows: .\mvnw.cmd test
```

실제 MySQL에 연결해 29개 항목을 검사합니다. GitHub에 올리면 GitHub Actions에서도 자동으로 실행됩니다.

## 배포

[Render](https://render.com) 무료 서버와 [TiDB Cloud](https://tidbcloud.com)(MySQL 호환 DB)에 배포했습니다. 설정은 `render.yaml`과 `Dockerfile`에 있습니다.
무료 서버는 CPU가 느려 시작이 오래 걸리므로, 이미지를 만들 때 클래스 정보를 미리 저장(CDS)하고 JVM 설정을 줄였습니다.

| 개발 환경에서 측정 | 기본 설정 | 적용 후 |
| --- | --- | --- |
| 시작에 쓴 CPU 시간 | 19.1초 | 4.7초 |
| 최대 메모리 | 379MB | 278MB |

## AI 활용

AI 도구(Claude)를 개발에 활용했습니다. 만들 기능과 기술, 방향은 직접 정하고, 코드 작성과 테스트는 AI와 함께 진행하고 있습니다.

## 한계와 다음 계획

- 카드 승인은 모의 구현이라 바로 끝나므로 트랜잭션 안에서 호출합니다. 실제 카드사를 연동한다면 승인 요청을 트랜잭션 밖으로 옮기고, 응답을 받지 못한 결제는 카드사에 조회해 상태를 확정해야 합니다.
- 거절된 결제를 다시 시도하면 마지막 결과만 남습니다.
- 통보받을 주소는 운영자가 환경 변수로만 설정합니다. 가맹점이 직접 등록하게 하려면 내부망 주소를 막는 검사가 필요합니다.
- 통보 서명용 비밀키를 DB에 원문으로 저장합니다. 실제 운영에서는 암호화해 저장해야 합니다.
- 지급 예정일은 주말만 제외하고 공휴일은 반영하지 않습니다.
- 정산 금액을 계산하는 데까지만 하고, 실제로 송금하지는 않습니다.
- API 요청 횟수 제한은 아직 없습니다.
