package com.kangfru.gateway

import io.ktor.server.application.*
import io.ktor.server.engine.*
import io.ktor.server.netty.*
import io.ktor.server.response.*
import io.ktor.server.routing.*
import kotlinx.coroutines.delay

/**
 * 실제 백엔드 서버 시뮬레이터
 * 각 서버가 독립적인 HTTP 서버로 동작
 */
class BackendServer(
    val name: String,
    val port: Int
) {
    private var server: NettyApplicationEngine? = null
    
    /**
     * HTTP 서버 시작
     */
    fun start() {
        server = embeddedServer(Netty, port = port) {
            routing {
                // 헬스체크
                get("/health") {
                    call.respondText("OK from $name")
                }
                
                // API 요청 처리
                get("/api/{path...}") {
                    val path = call.parameters.getAll("path")?.joinToString("/") ?: ""
                    
                    // 백엔드 처리 시뮬레이션 (10-50ms 랜덤 지연)
                    delay((10..50).random().toLong())
                    
                    call.respondText("""
                        {
                          "server": "$name",
                          "port": $port,
                          "path": "/$path",
                          "timestamp": ${System.currentTimeMillis()}
                        }
                    """.trimIndent())
                }
                
                // 기본 응답
                get("/") {
                    call.respondText("Backend Server: $name running on port $port")
                }
            }
        }.start(wait = false)
        
        println("✅ $name started on port $port")
    }
    
    /**
     * 서버 종료
     */
    fun stop() {
        server?.stop(1000, 2000)
        println("❌ $name stopped")
    }
    
    fun getUrl(): String = "http://localhost:$port"
}