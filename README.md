# payBridge

국내외 다양한 결제 수단(PG사)을 Spring Boot 환경에서 연동해보는 학습 및 테스트용 프로젝트입니다.

---

## 연동 대상

| 결제 수단 | 상태 | 지원 결제 방식 |
|-----------|------|----------------|
| 나이스페이 (NicePay) | 예정 | 카드, 가상계좌 |
| 카카오페이 (KakaoPay) | 예정 | 간편결제 |
| 네이버페이 (NaverPay) | 예정 | 간편결제 |
| 토스페이먼츠 (TossPayments) | 예정 | 카드, 계좌이체, 간편결제 |
| 페이코 (PAYCO) | 예정 | 간편결제 |

---

## 기술 스택

- **Language:** Java 17
- **Framework:** Spring Boot 4.0.5
- **Build:** Gradle 9.4.1
- **Testing:** JUnit 5

---

## 시작하기

### 요구 사항

- JDK 17 이상
- Gradle 9.4.1 (프로젝트 내 `gradlew.bat` 사용 권장)

### 빌드 및 실행

```bash
# 빌드
gradlew.bat build

# 실행
gradlew.bat bootRun

# 테스트
gradlew.bat test

# 클린 빌드
gradlew.bat clean build
```

### 환경 설정

`src/main/resources/application.properties`에서 각 PG사의 API 키 및 설정을 관리합니다.

```properties
# 예시
nicepay.client-id=your-client-id
nicepay.secret-key=your-secret-key

kakaopay.admin-key=your-admin-key
```

> 실제 API 키는 절대 코드에 하드코딩하지 않습니다. 환경변수 또는 별도 설정 파일을 사용하세요.

---

## 프로젝트 구조

```
src/
├── main/
│   ├── java/org/paybridge/
│   │   ├── controller/     # REST API 엔드포인트
│   │   ├── service/        # 비즈니스 로직
│   │   ├── repository/     # 데이터 접근 계층
│   │   ├── domain/         # 엔티티 및 도메인 모델
│   │   ├── dto/            # 요청/응답 DTO
│   │   ├── config/         # 설정 클래스
│   │   └── exception/      # 커스텀 예외
│   └── resources/
│       └── application.properties
└── test/
    └── java/org/paybridge/
```

---

## 문서

| 문서 | 설명 |
|------|------|
| [CONVENTIONS.md](docs/CONVENTIONS.md) | 코딩 컨벤션 및 Git 커밋 규칙 |
| [ARCHITECTURE.md](docs/ARCHITECTURE.md) | 아키텍처 및 API 설계 원칙 |
| [CODE_REVIEW.md](docs/CODE_REVIEW.md) | 코드 리뷰 가이드 및 PR 규칙 |
| [TESTING.md](docs/TESTING.md) | 테스트 작성 가이드 |
| [DESIGN_PATTERNS.md](docs/DESIGN_PATTERNS.md) | 디자인 패턴 가이드 |

---

## 참고 링크

- [나이스페이 개발자센터](https://developer.nicepay.co.kr)
- [카카오페이 개발자센터](https://developers.kakaopay.com)
- [네이버페이 개발자센터](https://developer.pay.naver.com)
- [토스페이먼츠 개발자센터](https://developers.tosspayments.com)
- [페이코 개발자센터](https://developers.payco.com)
