# Consistent Hash Load Balancer

Consistent Hashing 알고리즘을 학습하고 실제 API Gateway 라우팅에 적용해보는 프로젝트.

## 주요 기능

### 1. Consistent Hash Ring 구현
- TreeMap 기반 O(log n) 조회
- 가상 노드(Virtual Nodes)를 통한 균등 분산
- 노드 추가/제거 시 최소 재배치

### 2. 다양한 해시 함수 지원
- SimpleHash (hashCode)
- MurmurHash3 (Guava)
- MD5~~~~
- SHA-256

### 3. HTTP API Gateway 시뮬레이터
- Ktor 기반 Gateway 및 Backend 서버
- User-Id 헤더 기반 라우팅
- 비동기 병렬 요청 처리

### 4. 성능 분석 도구
- 분산 균등도 측정 (표준편차)
- 재배치 비율 측정
- 해시 함수 성능 비교
- 가상 노드 개수별 분산 품질 비교

## 프로젝트 구조
~~~~
```
src/main/kotlin/com/kangfru/
├── hash/
│   ├── ConsistentHashRing.kt    # 핵심 해시링 구현
│   ├── HashFunction.kt           # 해시 함수 인터페이스 및 구현체
│   └── Node.kt                   # 서버 노드 인터페이스
├── gateway/
│   ├── BackendServer.kt          # HTTP 백엔드 서버
│   └── LoadBalancer.kt           # API Gateway (라우터)
├── ConsistentHashLoadBalancer.kt # 분석 및 테스트
└── GatewaySimulator.kt           # HTTP 시뮬레이터
```

## 실행 방법

### 해시 함수 비교 테스트
```bash
./gradlew run
```

`ConsistentHashLoadBalancer.kt`의 main 함수에서 원하는 테스트 선택:
```kotlin
fun main() {
    compareHashFunctions()      // 해시 함수 성능 비교
    // compareVirtualNodeCounts() // 가상 노드 개수별 비교
    // testRehashing()            // 재배치 비율 측정
}
```

### API Gateway 시뮬레이터
```kotlin
// GatewaySimulator.kt 실행
```

Gateway(38080) + Backend 3대(38081-38083)가 실행되고 10,000개 요청을 병렬로 전송.

## 성능 테스트 결과

### 해시 함수 비교 (100K 키 라우팅)

| 해시 함수 | 속도 (ns/lookup) | 표준편차 | 분산 품질 | 용도 |
|-----------|------------------|----------|-----------|------|
| SimpleHash | 145 | 40,209 | 매우 나쁨 | 사용 금지 |~~~~
| MurmurHash3 | 179 | 1,725 | 우수 | **실무 추천** |
| MD5 | 829 | 4,643 | 보통 | 레거시 |
| SHA-256 | 1,160 | 1,402 | 최고 | 보안 필요 시 |

**결론**: MurmurHash3가 속도와 분산 품질 모두 최고. 실무에서 가장 많이 사용.

### 가상 노드 개수별 분산 품질 (100K 키, 10회 평균)

| 가상 노드 수 | 표준편차 | 평가 |
|--------------|----------|------|
| 10 | 5,411 | 나쁨 |
| 50 | 3,126 | 보통 |
| 100 | 3,360 | 보통 |
| **150** | **1,429** | **최적** |
| 200 | 2,391 | 보통 |

**결론**: 150개가 최적. 3의 배수여서 수학적으로 균등 분산.

### 재배치 비율 (서버 3대 → 4대)

- 이론적 최소: 25%
- 실제 측정: 28.22%
- 평가: 매우 우수 (일반 해싱은 약 75%)

## 핵심 개념

### Consistent Hashing이란?
서버를 추가/제거할 때 최소한의 키만 재배치하는 해싱 기법.

**일반 해싱 (Modulo)**
```
hash(key) % server_count
→ 서버 수 변경 시 대부분의 키 재배치 (약 75%)
```

**Consistent Hashing**
```
TreeMap + 가상 노드
→ 서버 수 변경 시 최소 재배치 (약 25%)
```

### 가상 노드(Virtual Nodes)
하나의 물리 서버를 링에 여러 번 배치해서 균등 분산을 보장.

```kotlin
// 서버 1대를 150개 위치에 배치
repeat(150) { i ->
    val hash = hash("$i#${server.id}")
    ring[hash] = server
}
```

### 실무 사용 사례
- Redis Cluster: 16384 슬롯
- Cassandra: 기본 256 가상 노드
- Memcached: ketama (MurmurHash)
- Nginx: consistent hash 지시자
- DynamoDB: 파티션 키 기반 라우팅

## 구현 특징

### 1. Stateless
Gateway는 어떤 상태도 저장하지 않음. 같은 User-Id는 해시 함수의 일관성으로 같은 서버로 라우팅됨.

### 2. TreeMap 사용
정렬된 맵으로 ceilingEntry()를 사용해 O(log n) 시간에 다음 서버 찾기.

### 3. Circular 구조
링의 끝에 도달하면 처음으로 돌아감.

```kotlin
ring.ceilingEntry(hash)?.value ?: ring.firstEntry().value
```

## 기술 스택

- Kotlin 2.2.21
- Ktor 2.3.7 (Server & Client)
- Guava 33.0.0 (MurmurHash3)
- Gradle

## 학습 포인트

1. Consistent Hashing 알고리즘 이해
2. 가상 노드의 필요성과 동작 원리
3. 해시 함수별 특성 (성능 vs 분산 품질)
4. TreeMap과 이진 탐색 활용
5. 비동기 HTTP 프로그래밍 (Coroutines)
6. 로드밸런싱과 캐시 히트율의 관계

## 참고

- 일반 해싱과 달리 서버 장애/추가 시 영향 최소화
- Sticky Session과는 다른 개념 (Stateless vs Stateful)
- 캐시 서버 분산, DB 샤딩 등에 활용
