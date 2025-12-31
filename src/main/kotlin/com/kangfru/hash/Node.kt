package com.kangfru.hash

interface Node {

    fun getIdentifier(): String

}

data class ServerNode(
    val name: String,
    val host: String,
    val port: Int
) : Node {
    override fun getIdentifier(): String = "$name:$host:$port"

    override fun toString(): String = name
}