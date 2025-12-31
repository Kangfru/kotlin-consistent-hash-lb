package com.kangfru.gateway

import com.kangfru.hash.ConsistentHashRing
import com.kangfru.hash.MurmurHash3Function
import com.kangfru.hash.ServerNode
import io.ktor.client.*
import io.ktor.client.engine.cio.*
import io.ktor.client.request.*
import io.ktor.client.statement.*
import io.ktor.server.application.*
import io.ktor.server.engine.*
import io.ktor.server.netty.*
import io.ktor.server.response.*
import io.ktor.server.routing.*

/**
 * API Gateway with Consistent Hash Load Balancing
 *
 * 들어오는 요청을 Consistent Hash 알고리즘으로 백엔드 서버에 분산
 */
class LoadBalancer(
    private val port: Int = 8080
) {
    private val hashRing = ConsistentHashRing<ServerNode>(MurmurHash3Function())
    private val httpClient = HttpClient(CIO)
    private var server: NettyApplicationEngine? = null

    // 통계
    private val stats = mutableMapOf<String, Int>()

    /**
     * 백엔드 서버 추가
     */
    fun addBackend(name: String, host: String, port: Int, virtualNodes: Int = 150) {
        val serverNode = ServerNode(name, host, port)
        hashRing.addNode(serverNode, virtualNodes)
        stats[name] = 0
        println("🔗 Backend added: $name ($host:$port)")
    }

    /**
     * Gateway 서버 시작
     */
    fun start() {
        server = embeddedServer(Netty, port = port) {
            routing {
                // 통계 조회
                get("/stats") { _ ->
                    val total = stats.values.sum()
                    val statsText = stats.entries.joinToString("\n") { (name, count) ->
                        val percentage = if (total > 0) (count * 100.0 / total) else 0.0
                        "$name: $count (${String.format("%.2f", percentage)}%)"
                    }
                    call.respondText("""
                        === Load Balancer Stats ===
                        Total requests: $total
                        
                        $statsText
                    """.trimIndent())
                }

                // 모든 요청을 라우팅
                get("/api/{path...}") { _ ->
                    // 라우팅 키 결정 (User-Id 헤더 또는 path 사용)
                    val userId = call.request.headers["User-Id"]
                    val path = call.parameters.getAll("path")?.joinToString("/") ?: ""
                    val routingKey = userId ?: path

                    // Consistent Hash로 백엔드 선택
                    val targetNode = hashRing.getNode(routingKey)

                    if (targetNode == null) {
                        call.respondText("No backend available", status = io.ktor.http.HttpStatusCode.ServiceUnavailable)
                        return@get
                    }

                    // 통계 업데이트
                    stats[targetNode.name] = stats.getOrDefault(targetNode.name, 0) + 1

                    try {
                        // 백엔드로 프록시
                        val backendUrl = "http://${targetNode.host}:${targetNode.port}/api/$path"
                        val response: HttpResponse = httpClient.get(backendUrl)

                        call.respondText(
                            text = response.bodyAsText(),
                            status = response.status
                        )
                    } catch (e: Exception) {
                        call.respondText(
                            "Backend error: ${e.message}",
                            status = io.ktor.http.HttpStatusCode.BadGateway
                        )
                    }
                }

                get("/") { _ ->
                    call.respondText("""
                        API Gateway with Consistent Hash Load Balancing
                        
                        Usage:
                        - GET /api/{path}              - Route to backend (by path)
                        - GET /api/{path} [User-Id: X] - Route to backend (by user)
                        - GET /stats                   - View distribution stats
                    """.trimIndent())
                }
            }
        }.start(wait = false)

        println("🚀 Load Balancer started on port $port")
    }

    /**
     * Gateway 종료
     */
    fun stop() {
        httpClient.close()
        server?.stop(1000, 2000)
        println("⛔ Load Balancer stopped")
    }

    /**
     * 통계 리셋
     */
    fun resetStats() {
        stats.keys.forEach { stats[it] = 0 }
    }
}