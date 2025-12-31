package com.kangfru

import com.kangfru.hash.*
import kotlin.math.pow
import kotlin.math.sqrt
import kotlin.system.measureNanoTime

fun main() {
//    basicTest()
//    val ring = ConsistentHashRing<ServerNode>()
//
//    // 서버 추가
//    val server1 = ServerNode("server-1", "localhost", 8081)
//    val server2 = ServerNode("server-2", "localhost", 8082)
//    val server3 = ServerNode("server-3", "localhost", 8083)
//
//    ring.addNode(server1)
//    ring.addNode(server2)
//    ring.addNode(server3)

//    analyzeDistribution(ring)
//    testRehashing(ring)
//    compareVirtualNodeCounts()
    compareHashFunctions()
}

fun basicTest() {
    val ring = ConsistentHashRing<ServerNode>()

    // 서버 3대 추가
    val server1 = ServerNode("server-1", "localhost", 8081)
    val server2 = ServerNode("server-2", "localhost", 8082)
    val server3 = ServerNode("server-3", "localhost", 8083)

    ring.addNode(server1)
    ring.addNode(server2)
    ring.addNode(server3)

    // 링 상태 확인
    ring.printRing()

    // 동일한 키는 항상 같은 노드로 가는지 확인
    val testKeys = listOf("user-100", "user-200", "user-300", "user-100")

    println("=== Routing Test ===")
    testKeys.forEach { key ->
        val node = ring.getNode(key)
        val keyHash = key.hashCode()
        println("Key: $key (hash: $keyHash) → ${node?.name}")
    }

    // 서버 하나 제거 후 재확인
    println("\n서버 1 제거...")
    ring.removeNode(server1)

    println("\n=== After Removal ===")
    testKeys.forEach { key ->
        val node = ring.getNode(key)
        println("Key: $key → ${node?.name}")
    }
}

fun analyzeDistribution(ring: ConsistentHashRing<ServerNode>, keyCount: Int = 10_000) {
    println("\n=== Distribution Test ($keyCount keys) ===")
    val distribution = mutableMapOf<String, Int>()

    repeat(keyCount) { i ->
        val node = ring.getNode("user-$i")
        val nodeName = node?.name ?: "null"
        distribution[nodeName] = distribution.getOrDefault(nodeName, 0) + 1
    }

    distribution.forEach { (name, count) ->
        val percentage = (count * 100.0) / keyCount
        println("$name: $count (${String.format("%.2f", percentage)}%)")
    }
}

fun testRehashing(ring: ConsistentHashRing<ServerNode>) {
    println("\n=== Rehashing Impact Test ===")

    // Before 매핑 저장
    val keys = (1..10000).map { "user-$it" }
    val beforeMapping = keys.associateWith { ring.getNode(it)?.name }

    // 새 서버 추가
    val server4 = ServerNode("server-4", "localhost", 8084)
    ring.addNode(server4)

    // 변경된 키 개수 계산
    val movedCount = keys.count { beforeMapping[it] != ring.getNode(it)?.name }
    val percentage = (movedCount * 100.0) / keys.size

    println("Keys moved: $movedCount / ${keys.size} (${String.format("%.2f", percentage)}%)")
}

// 가상 노드 개수별 비교
fun compareVirtualNodeCounts() {
    println("\n=== Virtual Node Count Comparison (100K keys, 10 runs) ===")

    listOf(10, 50, 100, 150, 200).forEach { vnodeCount ->
        // 10번 반복해서 평균
        val stdDevs = mutableListOf<Double>()

        repeat(10) { run ->
            val ring = ConsistentHashRing<ServerNode>()
            ring.addNode(ServerNode("s1", "localhost", 8081), vnodeCount)
            ring.addNode(ServerNode("s2", "localhost", 8082), vnodeCount)
            ring.addNode(ServerNode("s3", "localhost", 8083), vnodeCount)

            val dist = mutableMapOf<String, Int>()
            repeat(100000) { i ->  // 10만 개
                val node = ring.getNode("user-$run-$i")?.name ?: return@repeat
                dist[node] = dist.getOrDefault(node, 0) + 1
            }

            val mean = 100000.0 / 3
            val variance = dist.values.map { (it - mean).pow(2.0) }.average()
            stdDevs.add(sqrt(variance))
        }

        val avgStdDev = stdDevs.average()
        println("VNodes: $vnodeCount → Avg StdDev: ${String.format("%.2f", avgStdDev)}")
    }
}

/**
 * 여러 해시 함수를 비교: 성능 + 분산 품질
 */
fun compareHashFunctions() {
    println("\n=== Hash Function Comparison ===")
    println("Testing: 100K keys, 3 servers, 150 virtual nodes\n")
    
    val hashFunctions = listOf(
        SimpleHashFunction(),
        MurmurHash3Function(),
        MD5HashFunction(),
        SHA256HashFunction()
    )
    
    hashFunctions.forEach { hashFunc ->
        println("--- ${hashFunc.getName()} ---")
        
        // 1. 링 구성 시간 측정
        val setupTime = measureNanoTime {
            val ring = ConsistentHashRing<ServerNode>(hashFunc)
            ring.addNode(ServerNode("s1", "localhost", 8081), 150)
            ring.addNode(ServerNode("s2", "localhost", 8082), 150)
            ring.addNode(ServerNode("s3", "localhost", 8083), 150)
        }
        println("Setup time: ${setupTime / 1_000_000}ms")
        
        // 2. 라우팅 성능 측정
        val ring = ConsistentHashRing<ServerNode>(hashFunc)
        ring.addNode(ServerNode("s1", "localhost", 8081), 150)
        ring.addNode(ServerNode("s2", "localhost", 8082), 150)
        ring.addNode(ServerNode("s3", "localhost", 8083), 150)
        
        val routingTime = measureNanoTime {
            repeat(100_000) { i ->
                ring.getNode("user-$i")
            }
        }
        println("Route 100K keys: ${routingTime / 1_000_000}ms")
        println("Avg per lookup: ${routingTime / 100_000} ns")
        
        // 3. 분산 품질 측정
        val dist = mutableMapOf<String, Int>()
        repeat(100_000) { i ->
            val node = ring.getNode("user-$i")?.name ?: return@repeat
            dist[node] = dist.getOrDefault(node, 0) + 1
        }
        
        val mean = 100_000.0 / 3
        val variance = dist.values.map { (it - mean).pow(2.0) }.average()
        val stdDev = sqrt(variance)
        
        dist.forEach { (name, count) ->
            val percentage = (count * 100.0) / 100_000
            println("  $name: ${String.format("%.2f", percentage)}%")
        }
        println("Standard Deviation: ${String.format("%.2f", stdDev)}")
        println()
    }
}