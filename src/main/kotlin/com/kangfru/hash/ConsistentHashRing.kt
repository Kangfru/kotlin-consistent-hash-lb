package com.kangfru.hash

import java.util.TreeMap

class ConsistentHashRing<T : Node>(
    private val hashFunction: HashFunction = SHA256HashFunction()
) {
    private val ring = TreeMap<Int, T>()
    private val nodeToHashes = mutableMapOf<T, MutableList<Int>>()

    fun addNode(node: T, virtualNodeCount: Int = 100) {
        if (nodeToHashes.containsKey(node)) return
        val key = node.getIdentifier()
        val hashes = nodeToHashes.getOrPut(node) { mutableListOf() }
        repeat(virtualNodeCount) { index ->
            val hash = hashFunction.hash("$index#${key}")
            ring[hash] = node
            hashes.add(hash)
        }
    }

    fun removeNode(node: T) {
        nodeToHashes.remove(node)?.forEach { hash ->
            ring.remove(hash)
        }
    }

    fun getNode(key: String): T? {
        if (ring.isEmpty()) return null
        
        val hash = hashFunction.hash(key)
        val entry = ring.ceilingEntry(hash)
        
        return entry?.value ?: ring.firstEntry().value
    }

    fun printRing() {
        println("\n=== Hash Ring ===")
        println("Hash Function: ${hashFunction.getName()}")
        println("Nodes : ${nodeToHashes.size}, Positions: ${ring.size}")
        ring.forEach { (hash, node) ->
            println("$hash -> ${node.getIdentifier()}")
        }
    }

    fun getHashFunctionName(): String = hashFunction.getName()
}