package com.kangfru

import com.kangfru.gateway.BackendServer
import com.kangfru.gateway.LoadBalancer
import io.ktor.client.engine.cio.endpoint
import io.ktor.client.request.*
import io.ktor.client.statement.*
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.net.URL

/**
 * API Gateway 시뮬레이터
 * 
 * 구조:
 * - Backend 서버 3대 (38081, 38082, 38083)
 * - API Gateway 1대 (38080) - Consistent Hash 사용
 */
fun main() = runBlocking {
    println("=== Starting API Gateway Simulator ===\n")
    
    // 1. 백엔드 서버 3대 시작
    val backends = listOf(
        BackendServer("backend-1", 38081),
        BackendServer("backend-2", 38082),
        BackendServer("backend-3", 38083)
    )
    
    backends.forEach { it.start() }
    delay(1000) // 서버 시작 대기
    
    // 2. Load Balancer (Gateway) 시작
    val loadBalancer = LoadBalancer(port = 38080)
    backends.forEach { backend ->
        loadBalancer.addBackend(backend.name, "localhost", backend.port)
    }
    loadBalancer.start()
    delay(1000)
    
    println("\n=== System Ready ===")
    println("Gateway: http://localhost:38080")
    println("Backends: http://localhost:38081, 38082, 38083")
    println("\n--- Starting Load Test ---\n")
    
    // 3. 테스트 요청 전송
    testLoadBalancing()
    
    // 4. 통계 확인
    delay(2000)
    println("\n--- Final Statistics ---")
    val stats = URL("http://localhost:38080/stats").readText()
    println(stats)
    
    // 5. 종료
    println("\n=== Shutting down ===")
    loadBalancer.stop()
    backends.forEach { it.stop() }
    
    println("\n✅ Simulation complete!")
}

/**
 * 로드 밸런싱 테스트 (비동기 병렬 처리)
 */
suspend fun testLoadBalancing() {
    val requestCount = 1_000 // 요청 개수
    val concurrentRequests = 50 // 동시 요청 수

    println("Sending $requestCount requests (concurrent: $concurrentRequests)...\n")

    val client = io.ktor.client.HttpClient(io.ktor.client.engine.cio.CIO) {
        engine {
            maxConnectionsCount = 100
            endpoint {
                maxConnectionsPerRoute = 50
            }
        }
    }

    val startTime = System.currentTimeMillis()

    try {
        // 세마포어로 동시 요청 수 제한
        val semaphore = Semaphore(concurrentRequests)

        coroutineScope {
            val jobs = (0 until requestCount).map { i ->
                async {
                    semaphore.withPermit {
                        val userId = "user-${i % 50}" // 50명의 사용자

                        try {
                            val response = client.get("http://localhost:38080/api/data") {
                                header("User-Id", userId)
                            }

                            val body = response.bodyAsText()

                            if (i < 3) { // 처음 3개만 출력
                                println("Request $i (User: $userId):")
                                println(body)
                                println()
                            }

                            true // 성공
                        } catch (e: Exception) {
                            if (i < 10) {
                                println("Error on request $i: ${e.message}")
                            }
                            false // 실패
                        }
                    }
                }
            }

            // 모든 요청 완료 대기
            val results = jobs.awaitAll()
            val successCount = results.count { it }

            val elapsed = System.currentTimeMillis() - startTime

            println("✅ $requestCount requests completed in ${elapsed}ms")
            println("   Success: $successCount, Failed: ${requestCount - successCount}")
            println("   Throughput: ${requestCount * 1000 / elapsed} req/sec")
        }
    } finally {
        client.close()
    }
}
