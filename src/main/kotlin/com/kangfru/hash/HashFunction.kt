package com.kangfru.hash

import com.google.common.hash.Hashing
import java.nio.charset.StandardCharsets
import java.security.MessageDigest

/**
 * 해시 함수 인터페이스
 */
interface HashFunction {
    fun hash(key: String): Int
    fun getName(): String
}

/**
 * 기본 hashCode() 사용
 * 가장 빠르지만 분산 품질이 낮을 수 있음
 */
class SimpleHashFunction : HashFunction {
    override fun hash(key: String): Int = key.hashCode()
    override fun getName(): String = "SimpleHash (hashCode)"
}

/**
 * MurmurHash3 (32-bit)
 * 매우 빠르고 우수한 분산 품질
 * Non-cryptographic hash - 라우팅에 최적
 */
class MurmurHash3Function : HashFunction {
    private val hasher = Hashing.murmur3_32_fixed()
    
    override fun hash(key: String): Int {
        return hasher.hashString(key, StandardCharsets.UTF_8).asInt()
    }
    
    override fun getName(): String = "MurmurHash3"
}

/**
 * MD5 해시 함수
 * 빠르고 괜찮은 분산 품질
 */
class MD5HashFunction : HashFunction {
    private val md5 = MessageDigest.getInstance("MD5")
    
    override fun hash(key: String): Int {
        val hashBytes = md5.digest(key.toByteArray())
        md5.reset()
        
        // 앞 4바이트를 Int로 변환
        return ((hashBytes[0].toInt() and 0xFF) shl 24) or
               ((hashBytes[1].toInt() and 0xFF) shl 16) or
               ((hashBytes[2].toInt() and 0xFF) shl 8) or
               (hashBytes[3].toInt() and 0xFF)
    }
    
    override fun getName(): String = "MD5"
}

/**
 * SHA-256 해시 함수
 * 가장 느리지만 최고의 분산 품질과 보안
 */
class SHA256HashFunction : HashFunction {
    private val sha256 = MessageDigest.getInstance("SHA-256")
    
    override fun hash(key: String): Int {
        val hashBytes = sha256.digest(key.toByteArray())
        sha256.reset()
        
        // 앞 4바이트를 Int로 변환
        return ((hashBytes[0].toInt() and 0xFF) shl 24) or
               ((hashBytes[1].toInt() and 0xFF) shl 16) or
               ((hashBytes[2].toInt() and 0xFF) shl 8) or
               (hashBytes[3].toInt() and 0xFF)
    }
    
    override fun getName(): String = "SHA-256"
}