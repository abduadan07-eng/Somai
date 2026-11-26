package com.example.local

import com.google.firebase.Timestamp
import com.squareup.moshi.FromJson
import com.squareup.moshi.JsonAdapter
import com.squareup.moshi.Moshi
import com.squareup.moshi.ToJson
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import java.util.Date

class FirebaseTimestampAdapter {
    @ToJson
    fun toJson(timestamp: Timestamp?): Long? {
        return timestamp?.toDate()?.time
    }

    @FromJson
    fun fromJson(millis: Long?): Timestamp? {
        return millis?.let { Timestamp(Date(it)) }
    }
}

object SchoolJsonCodec {
    val moshi: Moshi = Moshi.Builder()
        .add(FirebaseTimestampAdapter())
        .addLast(KotlinJsonAdapterFactory())
        .build()

    inline fun <reified T> encode(value: T): String {
        val adapter: JsonAdapter<T> = moshi.adapter(T::class.java)
        return adapter.toJson(value)
    }

    inline fun <reified T> decode(json: String): T? {
        return try {
            val adapter: JsonAdapter<T> = moshi.adapter(T::class.java)
            adapter.fromJson(json)
        } catch (_: Exception) {
            null
        }
    }
}
